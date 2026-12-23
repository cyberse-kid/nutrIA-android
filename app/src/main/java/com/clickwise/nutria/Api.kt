package com.clickwise.nutria

import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/** Fallo con un mensaje en español listo para mostrar. */
class ApiException(message: String) : Exception(message)

/** La sesión ya no vale: hay que volver a entrar. */
class SessionExpired : Exception()

private const val NO_CONNECTION = "No se pudo conectar con el servidor. Inténtalo de nuevo."
private const val GENERIC_ERROR = "Algo ha fallado. Inténtalo de nuevo."

private val identityErrors = mapOf(
    "PasswordTooShort" to "La contraseña debe tener 6 caracteres o más.",
    "PasswordRequiresUpper" to "La contraseña necesita una mayúscula.",
    "PasswordRequiresLower" to "La contraseña necesita una minúscula.",
    "PasswordRequiresDigit" to "La contraseña necesita un número.",
    "PasswordRequiresNonAlphanumeric" to "La contraseña necesita un símbolo.",
    "DuplicateUserName" to "Ya existe una cuenta con ese correo.",
    "DuplicateEmail" to "Ya existe una cuenta con ese correo.",
    "InvalidEmail" to "El correo no es válido.",
)

/** Cliente de la API. Las llamadas bloquean: hay que hacerlas fuera del hilo principal. */
class Api(private val baseUrl: String, private val sessionFile: File) {
    private class Tokens(val access: String, val refresh: String)
    private class Response(val code: Int, val body: String)

    // Cambia al entrar o salir, para que una respuesta tardía no toque la sesión siguiente.
    private var generation = 0
    private val refreshLock = Any()

    val hasSession: Boolean get() = readTokens() != null

    fun register(email: String, password: String) {
        check(send("POST", "/register", credentials(email, password)))
    }

    fun login(email: String, password: String) {
        val response = send("POST", "/login", credentials(email, password))
        if (response.code == 401) {
            throw ApiException(
                if ("LockedOut" in response.body) "Demasiados intentos. Espera unos minutos."
                else "Correo o contraseña incorrectos.",
            )
        }
        val tokens = parseTokens(check(response))
        synchronized(this) {
            generation++
            save(tokens)
        }
    }

    @Synchronized
    fun logout() {
        generation++
        sessionFile.delete()
    }

    fun day(date: LocalDate): List<Meal> = parseDay(authorized("GET", "/days/$date"))

    /** Devuelve el id de la comida creada, o null si la respuesta no se puede leer (ya está guardada igualmente). */
    fun addMeal(photo: File, date: LocalDate, notes: String): Int? {
        val boundary = "nutria-${System.nanoTime()}"
        val text = notes.trim()
        val notesPart = if (text.isEmpty()) "" else {
            "--$boundary\r\nContent-Disposition: form-data; name=\"notes\"\r\n" +
                "Content-Type: text/plain; charset=utf-8\r\n\r\n$text\r\n"
        }
        val head = "--$boundary\r\nContent-Disposition: form-data; name=\"date\"\r\n\r\n$date\r\n" + notesPart +
            "--$boundary\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"photo.jpg\"\r\n" +
            "Content-Type: image/jpeg\r\n\r\n"
        val image = try {
            photo.readBytes()
        } catch (_: IOException) {
            throw ApiException("No se pudo leer la foto.")
        }
        val body = head.toByteArray() + image + "\r\n--$boundary--\r\n".toByteArray()
        val reply = authorized("POST", "/meals", body, "multipart/form-data; boundary=$boundary")
        return try {
            JSONObject(reply).getInt("id")
        } catch (_: JSONException) {
            null
        }
    }

    private fun authorized(method: String, path: String, body: ByteArray? = null, type: String = ""): String {
        val (started, tokens) = synchronized(this) { generation to readTokens() }
        if (tokens == null) throw SessionExpired()
        var response = send(method, path, body, type, tokens.access)
        if (response.code == 401) response = send(method, path, body, type, renew(tokens.access, started))
        return check(response)
    }

    private fun renew(stale: String, started: Int): String = synchronized(refreshLock) {
        val tokens = synchronized(this) {
            if (generation != started) throw ApiException(GENERIC_ERROR)
            readTokens() ?: throw SessionExpired()
        }
        // Otro hilo ya lo renovó mientras se esperaba.
        if (tokens.access != stale) return tokens.access
        val response = send("POST", "/refresh", json("refreshToken" to tokens.refresh))
        synchronized(this) {
            if (generation != started) throw ApiException(GENERIC_ERROR)
            if (response.code == 401) {
                sessionFile.delete()
                throw SessionExpired()
            }
            parseTokens(check(response)).also(::save).access
        }
    }

    private fun send(
        method: String,
        path: String,
        body: ByteArray? = null,
        type: String = "application/json",
        token: String? = null,
    ): Response = try {
        val connection = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 30_000
            // Azure gratis arranca lento y la IA tarda.
            connection.readTimeout = 120_000
            connection.requestMethod = method
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", type)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val reply = try {
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } catch (e: IOException) {
                // Con un 2xx el servidor ya hizo el cambio: no es un fallo que invite a repetirlo.
                if (code !in 200..299) throw e
                ""
            }
            Response(code, reply)
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        throw ApiException(NO_CONNECTION)
    }

    private fun check(response: Response): String {
        // Azure gratis responde 503 mientras despierta.
        if (response.code == 503) throw ApiException("El servidor está arrancando. Inténtalo de nuevo en un minuto.")
        if (response.code !in 200..299) throw ApiException(errorMessage(response.body))
        return response.body
    }

    private fun json(vararg fields: Pair<String, String>) = JSONObject(mapOf(*fields)).toString().toByteArray()

    private fun credentials(email: String, password: String) = json("email" to email, "password" to password)

    @Synchronized
    private fun readTokens(): Tokens? = try {
        parseTokens(sessionFile.readText())
    } catch (_: IOException) {
        null
    } catch (_: ApiException) {
        null
    }

    private fun save(tokens: Tokens) {
        try {
            // Temporal y renombrado: el archivo nunca queda a medias.
            val temp = File(sessionFile.path + ".tmp")
            temp.writeBytes(json("accessToken" to tokens.access, "refreshToken" to tokens.refresh))
            if (!temp.renameTo(sessionFile)) throw IOException()
        } catch (_: IOException) {
            throw ApiException("No se pudo guardar la sesión.")
        }
    }

    private fun parseTokens(body: String): Tokens = try {
        val json = JSONObject(body)
        Tokens(json.getString("accessToken"), json.getString("refreshToken"))
    } catch (_: JSONException) {
        throw ApiException(GENERIC_ERROR)
    }
}

/** Comidas de la respuesta de `GET /days/{fecha}`, en el mismo orden. */
fun parseDay(body: String): List<Meal> = try {
    val meals = JSONObject(body).getJSONArray("meals")
    List(meals.length()) {
        val meal = meals.getJSONObject(it)
        Meal(
            id = meal.getInt("id"),
            eatenAt = OffsetDateTime.parse(meal.getString("eatenAt")).toInstant(),
            name = meal.getString("name"),
            description = meal.getString("description"),
            calories = meal.getInt("calories"),
            proteinG = meal.getInt("proteinG"),
            carbsG = meal.getInt("carbsG"),
            fatG = meal.getInt("fatG"),
        )
    }
} catch (_: JSONException) {
    throw ApiException(GENERIC_ERROR)
} catch (_: DateTimeParseException) {
    throw ApiException(GENERIC_ERROR)
}

/** Mensaje para el usuario a partir del cuerpo de una respuesta de error. */
fun errorMessage(body: String): String = try {
    val json = JSONObject(body)
    val errors = json.optJSONObject("errors")
    if (errors != null && errors.length() > 0) {
        errors.keys().asSequence().map { identityErrors[it] ?: GENERIC_ERROR }.distinct().joinToString("\n")
    } else {
        json.optString("detail").ifBlank { GENERIC_ERROR }
    }
} catch (_: JSONException) {
    GENERIC_ERROR
}
