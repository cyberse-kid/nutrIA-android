package com.clickwise.nutria

import android.Manifest
import android.content.ActivityNotFoundException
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.clickwise.nutria.ui.HomeScreen
import com.clickwise.nutria.ui.LoginScreen
import com.clickwise.nutria.ui.theme.NutrIATheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: NutriaViewModel by viewModels()

    private val askNotifications = registerForActivityResult(RequestPermission()) {}

    // Si el permiso ya está concedido, Android responde sin mostrar el diálogo.
    private val askCamera = registerForActivityResult(RequestPermission()) { granted ->
        if (granted) openCamera() else toast("Activa el permiso de cámara en los ajustes de la app")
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
                if (model.loggedIn) {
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
                        photoFile = model::photoFile,
                        onSelectDay = model::selectDay,
                        onReloadDay = model::reloadDay,
                        onTakePhoto = { askCamera.launch(Manifest.permission.CAMERA) },
                        onPickPhoto = ::openGallery,
                        onNotesChange = model::onNotesChange,
                        onSendPhoto = model::sendPhoto,
                        onDiscardPhoto = model::discard,
                        onSaveProfile = model::saveProfile,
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
        // Antes de Android 13 las notificaciones no necesitan permiso.
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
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
