package com.clickwise.nutria

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ApiTest {
    private val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    private val sessionFile = File(dir, "test-session.json").apply { delete() }
    private val photo = File(dir, "test-photo.jpg").apply { writeText("jpeg") }

    private val server = FakeServer()
    private val responses = server.responses
    private val requests = server.requests
    private val api = Api(server.url, sessionFile)

    @After
    fun close() {
        server.close()
        sessionFile.delete()
        photo.delete()
    }

    private fun tokens(n: Int) = 200 to """{"accessToken":"a$n","refreshToken":"r$n"}"""

    private fun logIn() {
        responses.add(tokens(1))
        api.login("a@b.es", "Secreta1!")
        requests.clear()
    }

    @Test
    fun loginStoresSession() {
        responses.add(tokens(1))
        api.login("a@b.es", "Secreta1!")

        assertTrue(api.hasSession)
        assertTrue(Api("http://127.0.0.1:1", sessionFile).hasSession)
        assertFalse(sessionFile.readText().contains("Secreta1!"))
        assertEquals("POST /login HTTP/1.1", requests.single().line)
    }

    @Test
    fun expiredTokenIsRefreshedAndRequestRetried() {
        logIn()
        val meal = """{"id":1,"eatenAt":"2026-12-23T03:10:00.123456+00:00","date":"2026-12-23","name":"Manzana",
            "description":"180 g","calories":95,"proteinG":0,"carbsG":25,"fatG":0}"""
        responses.addAll(listOf(401 to "", tokens(2), 200 to """{"meals":[$meal]}"""))

        val meals = api.day(LocalDate.of(2026, 12, 23))

        assertEquals("Manzana", meals.single().name)
        val sent = requests.toList()
        assertEquals(
            listOf("GET /days/2026-12-23 HTTP/1.1", "POST /refresh HTTP/1.1", "GET /days/2026-12-23 HTTP/1.1"),
            sent.map { it.line },
        )
        assertTrue(sent[1].body.contains("r1"))
        assertEquals("Bearer a2", sent[2].headers["authorization"])
    }

    @Test
    fun rejectedRefreshEndsSession() {
        logIn()
        responses.addAll(listOf(401 to "", 401 to ""))

        assertThrows(SessionExpired::class.java) { api.day(LocalDate.of(2026, 12, 23)) }
        assertFalse(api.hasSession)
    }

    @Test
    fun mealErrorShowsDetail() {
        logIn()
        responses.add(422 to """{"detail":"No veo comida en la foto."}""")

        val error = assertThrows(ApiException::class.java) { api.addMeal(photo, LocalDate.of(2026, 12, 23), "   ") }

        assertEquals("No veo comida en la foto.", error.message)
        val body = requests.single().body
        assertTrue(body.contains("name=\"date\"\r\n\r\n2026-12-23\r\n"))
        assertTrue(body.contains("filename=\"photo.jpg\"\r\nContent-Type: image/jpeg\r\n\r\njpeg\r\n"))
        assertFalse(body.contains("name=\"notes\""))
    }

    @Test
    fun notesAreSentTrimmedInUtf8() {
        logIn()
        responses.add(200 to "{}")

        api.addMeal(photo, LocalDate.of(2026, 12, 23), "  150 g de ñoquis con jamón \n")

        // El servidor de la prueba decodifica el cuerpo como UTF-8.
        assertTrue(
            requests.single().body.contains(
                "name=\"notes\"\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n150 g de ñoquis con jamón\r\n",
            ),
        )
    }

    @Test
    fun startingServerKeepsSession() {
        logIn()
        responses.addAll(listOf(401 to "", 503 to "<html>Service Unavailable</html>"))

        val error = assertThrows(ApiException::class.java) { api.day(LocalDate.of(2026, 12, 23)) }

        assertEquals("El servidor está arrancando. Inténtalo de nuevo en un minuto.", error.message)
        assertTrue(api.hasSession)
    }

    @Test
    fun passwordErrorIsTranslated() {
        responses.add(400 to """{"errors":{"PasswordRequiresDigit":["Passwords must have a digit."]}}""")

        val error = assertThrows(ApiException::class.java) { api.register("a@b.es", "Secreta!") }

        assertEquals("La contraseña necesita un número.", error.message)
    }
}
