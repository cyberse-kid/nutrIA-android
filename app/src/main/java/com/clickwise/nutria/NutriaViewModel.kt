package com.clickwise.nutria

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

const val MAX_NOTES = 500

// shortcut: guarda una sola foto pendiente, la siguiente la sustituye; hacer una cola si se pierden fotos sin cobertura.
class NutriaViewModel @JvmOverloads constructor(
    private val app: Application,
    private val api: Api = Api(BuildConfig.API_URL, File(app.noBackupFilesDir, "session.json")),
    // Las pruebas pasan otra carpeta para no tocar los datos reales.
    dir: File = app.noBackupFilesDir,
    private val updater: Updater = Updater(BuildConfig.UPDATES_URL),
    private val updates: File = File(app.cacheDir, "updates"),
    private val stepCounter: StepCounter = StepCounter(app),
) : AndroidViewModel(app) {
    // Rutas fijas: si Android cierra la app mientras la cámara está abierta, al volver se encuentra la foto.
    private val original = File(app.cacheDir, "camera/original.jpg")
    private val shrunk = File(app.cacheDir, "camera/shrunk.jpg")
    private val pending = File(dir, "pending.jpg")
    private val pendingNotes = File(dir, "pending.txt")
    private val photos = File(dir, "photos")
    private val profileFile = File(dir, "profile.json")
    private val trainingFile = File(dir, "training.json")
    private val temp = File(dir, "saving.tmp")
    private val filesLock = Any()

    // Un solo hilo: las escrituras llegan al disco en orden.
    private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)

    var loggedIn by mutableStateOf(api.hasSession)
        private set
    var busy by mutableStateOf(false)
        private set
    var formError by mutableStateOf<String?>(null)
        private set

    /** El día en curso (empieza a las 5:00); la interfaz usa este mismo. */
    var today by mutableStateOf(nutriaDay(LocalDateTime.now()))
        private set
    var day by mutableStateOf(today)
        private set
    var meals by mutableStateOf(emptyList<Meal>())
        private set
    var loading by mutableStateOf(false)
        private set
    var dayError by mutableStateOf<String?>(null)
        private set

    var photo by mutableStateOf<ImageBitmap?>(null)
        private set
    var preparing by mutableStateOf(false)
        private set
    var notes by mutableStateOf("")
        private set
    var sending by mutableStateOf(false)
        private set
    var photoError by mutableStateOf<String?>(null)
        private set

    var profile by mutableStateOf<Profile?>(null)
        private set

    /** Null hasta que se lee el archivo; antes no se cambia nada, para no pisarlo. */
    var training by mutableStateOf<Training?>(null)
        private set

    /** De hoy, en orden de llegada. */
    var rewards by mutableStateOf(emptyList<Reward>())
        private set

    /** Null hasta la primera lectura. */
    var steps by mutableStateOf<Steps?>(null)
        private set

    var update by mutableStateOf<Update?>(null)
        private set

    private var loadJob: Job? = null
    private var updateJob: Job? = null

    init {
        viewModelScope.launch {
            val (saved, text) = withContext(Dispatchers.IO) {
                load(pending) to if (pendingNotes.exists()) pendingNotes.readText() else ""
            }
            if (photo == null && saved != null) {
                photo = saved
                notes = text
            }
        }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { loadProfile() }
            // Sin pisar uno guardado mientras se leía.
            if (profile == null) profile = saved
        }
        viewModelScope.launch { training = withContext(Dispatchers.IO) { loadTraining() } }
        if (loggedIn) reloadDay()
    }

    fun login(email: String, password: String) = enter { api.login(email.trim(), password) }

    fun register(email: String, password: String) = enter {
        api.register(email.trim(), password)
        api.login(email.trim(), password)
    }

    fun clearFormError() {
        formError = null
    }

    fun logout() {
        // Cancelar primero: una respuesta tardía no debe volver a crear nada.
        // La actualización sigue: cancelada se quedaría colgada.
        viewModelScope.coroutineContext.job.children.filter { it != updateJob }.forEach { it.cancel() }
        api.logout()
        original.delete()
        shrunk.delete()
        pending.delete()
        // El candado espera a una escritura en curso; las que no hayan empezado ya están canceladas.
        synchronized(filesLock) {
            profileFile.delete()
            trainingFile.delete()
            temp.delete()
        }
        profile = null
        training = Training()
        rewards = emptyList()
        loggedIn = false
        busy = false
        formError = null
        meals = emptyList()
        loading = false
        dayError = null
        photo = null
        preparing = false
        sending = false
        photoError = null
        onNotesChange("")
    }

    /** Relee los pasos cada pocos segundos hasta que se cancele. */
    suspend fun followSteps() {
        while (true) {
            refreshSteps()
            delay(10_000)
        }
    }

    suspend fun refreshSteps() {
        val now = LocalDateTime.now()
        steps = try {
            withContext(Dispatchers.IO) { stepCounter.today(now) }
        } catch (e: IOException) {
            Log.e("NutrIA", "No se pudieron leer los pasos", e)
            // Un fallo suelto no borra lo que ya se veía.
            steps as? Steps.Count ?: Steps.Unavailable
        }
        // shortcut: solo cuenta si se abre la app ese mismo día; leer también los pasos de ayer si se echa en falta.
        val count = (steps as? Steps.Count)?.value ?: return
        if (loggedIn && count >= STEP_GOAL) earn(nutriaDay(now), STEPS_SOURCE, "¡10.000 pasos!", STEP_CALORIES)
    }

    fun saveRoutine(routine: Routine) = training?.let { changeTraining(it.save(routine)) }

    fun deleteRoutine(id: Long) = training?.let { saved ->
        changeTraining(saved.copy(routines = saved.routines.filter { it.id != id }))
    }

    fun markRoutine(routine: Routine, done: Boolean) =
        earn(today, routine.id.toString(), routine.name, if (done) routine.calories(profile?.weightKg) else 0)

    fun onRewardShown() {
        rewards = rewards.drop(1)
    }

    private fun earn(date: LocalDate, source: String, title: String, calories: Int) {
        changeTraining(training?.record(date, source, calories) ?: return)
        rewards = rewards.filter { it.source != source }
        if (calories > 0 && date == today) rewards += Reward(source, title, calories)
    }

    private fun changeTraining(value: Training) {
        training = value
        viewModelScope.launch {
            try {
                write(trainingFile, value.toJson())
            } catch (e: IOException) {
                Log.e("NutrIA", "No se pudieron guardar los ejercicios", e)
                Toast.makeText(app, "No se pudieron guardar tus ejercicios. Inténtalo de nuevo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Escribe aparte y renombra: si se corta a medias, queda lo anterior. */
    private suspend fun write(file: File, text: String) = withContext(writeDispatcher) {
        synchronized(filesLock) {
            ensureActive()
            temp.writeText(text)
            if (!temp.renameTo(file)) throw IOException("No se pudo guardar ${file.name}")
        }
    }

    fun checkUpdate() {
        if (updateJob?.isActive == true) return
        updateJob = viewModelScope.launch {
            val latest = withContext(Dispatchers.IO) { updater.latestVersion() } ?: return@launch
            // Cortar un envío podría duplicar la comida.
            while (sending || preparing) delay(200)
            val current = update
            when {
                latest <= BuildConfig.VERSION_CODE -> update = null
                current is Update.Ready && current.version == latest && current.file.exists() -> Unit
                else -> fetchUpdate(latest)
            }
        }
    }

    fun downloadUpdate(version: Int) {
        if (updateJob?.isActive == true) return
        updateJob = viewModelScope.launch { fetchUpdate(version) }
    }

    private suspend fun fetchUpdate(version: Int) {
        val apk = File(updates, "nutria-$version.apk")
        update = Update.Downloading(version, 0)
        update = try {
            withContext(Dispatchers.IO) {
                updater.download(version, apk) {
                    ensureActive()
                    update = Update.Downloading(version, it)
                }
            }
            Update.Ready(version, apk)
        } catch (e: IOException) {
            Log.e("NutrIA", "No se pudo descargar la actualización", e)
            Update.Failed(version)
        }
    }

    fun saveProfile(value: Profile, onSaved: () -> Unit) {
        viewModelScope.launch {
            try {
                write(profileFile, value.toJson())
                profile = value
                Toast.makeText(app, "Datos guardados", Toast.LENGTH_SHORT).show()
                onSaved()
            } catch (e: IOException) {
                Log.e("NutrIA", "No se pudo guardar el perfil", e)
                Toast.makeText(app, "No se pudieron guardar tus datos. Inténtalo de nuevo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun selectDay(date: LocalDate) {
        if (date != day) meals = emptyList()
        day = date
        reloadDay()
    }

    fun reloadDay() {
        loadJob?.cancel()
        val date = day
        loading = true
        dayError = null
        loadJob = viewModelScope.launch {
            try {
                meals = withContext(Dispatchers.IO) { api.day(date) }
            } catch (e: ApiException) {
                dayError = e.message
            } catch (_: SessionExpired) {
                expire()
            }
            loading = false
        }
    }

    /** Mientras la app está a la vista, cambia de día al llegar la hora de corte. No termina: se cancela. */
    suspend fun followDay() {
        while (true) {
            refreshToday()
            val next = nextDayStart(LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant()
            delay(Duration.between(Instant.now(), next).toMillis().coerceAtLeast(1_000))
        }
    }

    private fun refreshToday() {
        val now = nutriaDay(LocalDateTime.now())
        if (now == today) return
        // Quien miraba «Hoy» pasa al día nuevo; otro día elegido se respeta.
        val following = day == today
        today = now
        rewards = emptyList()
        if (!following) return
        if (loggedIn) selectDay(now) else day = now
    }

    /** Dirección donde la cámara debe dejar la foto. */
    fun cameraTarget(): Uri {
        original.parentFile?.mkdirs()
        return FileProvider.getUriForFile(app, "${app.packageName}.files", original)
    }

    fun onPhotoTaken() = prepare {}

    fun onPhotoPicked(uri: Uri) = prepare {
        original.parentFile?.mkdirs()
        val input = app.contentResolver.openInputStream(uri) ?: throw IOException("No se pudo abrir la imagen")
        input.use { original.outputStream().use { output -> input.copyTo(output) } }
    }

    fun onNotesChange(text: String) {
        // Sin partir un emoji por la mitad al recortar.
        val limited = text.take(MAX_NOTES).dropLastWhile { it.isHighSurrogate() }
        notes = limited
        viewModelScope.launch(writeDispatcher) {
            try {
                if (limited.isEmpty()) pendingNotes.delete() else pendingNotes.writeText(limited)
            } catch (e: IOException) {
                Log.e("NutrIA", "No se pudo guardar la descripción", e)
            }
        }
    }

    fun sendPhoto() {
        if (preparing || sending || photo == null) return
        sending = true
        photoError = null
        val text = notes
        viewModelScope.launch {
            try {
                val date = withContext(Dispatchers.IO) {
                    val taken = pending.lastModified()
                    val date = nutriaDay(LocalDateTime.ofInstant(Instant.ofEpochMilli(taken), ZoneId.systemDefault()))
                    val id = api.addMeal(pending, date, text)
                    // Solo si sigue siendo la foto enviada.
                    if (pending.lastModified() == taken) keepPhoto(id)
                    date
                }
                photo = null
                onNotesChange("")
                if (date == day) reloadDay()
            } catch (e: ApiException) {
                photoError = e.message
            } catch (_: SessionExpired) {
                expire()
            }
            sending = false
        }
    }

    /** Dónde está, si la hay, la foto de una comida registrada. */
    fun photoFile(id: Int) = File(photos, "$id.jpg")

    // No se borran al salir: el id es único en el servidor y solo se enseñan junto a su comida, así que otra cuenta no las ve.
    // shortcut: solo están en este móvil y se pierden al desinstalar; subirlas a la API si se quieren en varios móviles.
    private fun keepPhoto(id: Int?) {
        if (id != null) {
            photos.mkdirs()
            if (pending.renameTo(photoFile(id))) return
        }
        Log.e("NutrIA", "No se pudo conservar la foto de la comida")
        pending.delete()
    }

    fun discard() {
        if (preparing || sending) return
        pending.delete()
        photo = null
        photoError = null
        onNotesChange("")
    }

    /** [fetch] deja la imagen en [original]; después se reduce y queda pendiente de envío. */
    private fun prepare(fetch: () -> Unit) {
        if (preparing || sending) return
        preparing = true
        viewModelScope.launch {
            try {
                val taken = withContext(Dispatchers.IO) {
                    fetch()
                    shrinkPhoto(original, shrunk)
                    original.delete()
                    load(shrunk)
                }
                // Se renombra aquí, ya en el hilo principal, para que no reaparezca tras cerrar sesión.
                if (!shrunk.renameTo(pending)) throw IOException("No se pudo mover la foto")
                photo = taken
                photoError = null
                onNotesChange("")
            } catch (e: IOException) {
                photoFailed(e)
            } catch (e: SecurityException) {
                photoFailed(e)
            }
            preparing = false
        }
    }

    private fun photoFailed(e: Exception) {
        Log.e("NutrIA", "No se pudo preparar la foto", e)
        Toast.makeText(app, "No se pudo guardar la foto. Inténtalo de nuevo.", Toast.LENGTH_LONG).show()
    }

    private fun enter(call: () -> Unit) {
        if (busy) return
        busy = true
        formError = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { call() }
                loggedIn = true
                refreshToday()
                selectDay(today)
            } catch (e: ApiException) {
                formError = e.message
            }
            busy = false
        }
    }

    // La foto pendiente se conserva para enviarla al volver a entrar.
    private fun expire() {
        loadJob?.cancel()
        loggedIn = false
        formError = "Tu sesión ha caducado. Vuelve a entrar."
        meals = emptyList()
        loading = false
        dayError = null
    }

    private fun loadProfile(): Profile? = try {
        profileFromJson(profileFile.readText())
    } catch (_: IOException) {
        null
    } catch (_: JSONException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun loadTraining(): Training = try {
        trainingFromJson(trainingFile.readText())
    } catch (_: IOException) {
        Training()
    } catch (e: JSONException) {
        Training().also { Log.e("NutrIA", "Ejercicios ilegibles", e) }
    } catch (e: DateTimeException) {
        Training().also { Log.e("NutrIA", "Ejercicios ilegibles", e) }
    }

    private fun load(file: File) = BitmapFactory.decodeFile(file.path)?.asImageBitmap()
}
