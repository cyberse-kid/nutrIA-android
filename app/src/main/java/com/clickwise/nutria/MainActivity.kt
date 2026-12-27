package com.clickwise.nutria

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.activity.viewModels
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.clickwise.nutria.ui.HomeScreen
import com.clickwise.nutria.ui.LoginScreen
import com.clickwise.nutria.ui.UpdateScreen
import com.clickwise.nutria.ui.theme.NutrIATheme
import com.clickwise.nutria.ui.theme.Palette
import com.clickwise.nutria.ui.theme.palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {
    private val model: NutriaViewModel by viewModels()

    private val askNotifications = registerForActivityResult(RequestPermission()) {}

    // Si el permiso ya está concedido, Android responde sin mostrar el diálogo.
    private val askCamera = registerForActivityResult(RequestPermission()) { granted ->
        if (granted) openCamera() else toast("Activa el permiso de cámara en los ajustes de la app")
    }

    private val askSteps = registerForActivityResult(RequestPermission()) { granted ->
        if (granted) {
            lifecycleScope.launch { model.refreshSteps() }
        } else {
            toast("Activa el permiso de actividad física en los ajustes de la app")
        }
    }

    private val takePicture = registerForActivityResult(TakePicture()) { taken ->
        if (taken) model.onPhotoTaken()
    }

    // El selector de fotos del sistema no necesita ningún permiso.
    private val pickPhoto = registerForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) model.onPhotoPicked(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBars, navigationBarStyle = darkBars)
        setContent {
            NutrIATheme {
                val update = model.update
                // Sustituye a todo lo demás, incluidos diálogos y hojas.
                if (update != null) {
                    UpdateScreen(update, onInstall = ::install, onRetry = { model.downloadUpdate(update.version) })
                } else if (model.loggedIn) {
                    HomeScreen(
                        today = model.today,
                        day = model.day,
                        meals = model.meals,
                        loading = model.loading,
                        dayError = model.dayError,
                        photo = model.photo,
                        preparing = model.preparing,
                        notes = model.notes,
                        sending = model.sending,
                        photoError = model.photoError,
                        profile = model.profile,
                        stepCount = model.steps,
                        training = model.training ?: Training(),
                        rewards = model.rewards,
                        photoFile = model::photoFile,
                        onSelectDay = model::selectDay,
                        onReloadDay = model::reloadDay,
                        onTakePhoto = { askCamera.launch(Manifest.permission.CAMERA) },
                        onPickPhoto = ::openGallery,
                        onNotesChange = model::onNotesChange,
                        onSendPhoto = model::sendPhoto,
                        onDiscardPhoto = model::discard,
                        onSaveProfile = model::saveProfile,
                        // Solo se ofrece si falta el permiso, y eso no pasa antes de Android 10.
                        onAllowSteps = { askSteps.launch("android.permission.ACTIVITY_RECOGNITION") },
                        onSaveRoutine = { model.saveRoutine(it) },
                        onDeleteRoutine = { model.deleteRoutine(it) },
                        onMarkRoutine = model::markRoutine,
                        onRewardShown = model::onRewardShown,
                        onLogout = model::logout,
                    )
                } else {
                    LoginScreen(
                        busy = model.busy,
                        error = model.formError,
                        onLogin = model::login,
                        onRegister = model::register,
                        onModeChange = model::clearFormError,
                    )
                }
            }
        }
        // Al volver a primer plano se comprueba el día, y con la app delante se espera al siguiente.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { model.followDay() } }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { model.followSteps() } }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { followHour() } }
        // Antes de Android 13 las notificaciones no necesitan permiso.
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Cambia los colores al empezar cada hora. No termina: se cancela. */
    private suspend fun followHour() {
        while (true) {
            val now = LocalDateTime.now()
            palette = Palette(now.hour)
            delay(Duration.between(now, now.truncatedTo(ChronoUnit.HOURS).plusHours(1)).toMillis().coerceAtLeast(1_000))
        }
    }

    override fun onStart() {
        super.onStart()
        model.checkUpdate()
    }

    // Obsoleta, pero con ACTION_VIEW Android pregunta con qué abrir el APK si hay otra app que los acepte.
    @Suppress("DEPRECATION")
    private fun install() {
        val ready = model.update as? Update.Ready ?: return
        // El sistema puede haber vaciado la caché.
        if (!ready.file.exists()) return model.downloadUpdate(ready.version)
        val uri = FileProvider.getUriForFile(this, "$packageName.files", ready.file)
        try {
            startActivity(
                Intent(Intent.ACTION_INSTALL_PACKAGE)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        } catch (_: ActivityNotFoundException) {
            toast("No se pudo abrir el instalador de Android")
        }
    }

    private fun openCamera() {
        try {
            takePicture.launch(model.cameraTarget())
        } catch (_: ActivityNotFoundException) {
            toast("No hay ninguna app de cámara instalada")
        }
    }

    private fun openGallery() {
        try {
            pickPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            toast("No hay ninguna app de galería instalada")
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
