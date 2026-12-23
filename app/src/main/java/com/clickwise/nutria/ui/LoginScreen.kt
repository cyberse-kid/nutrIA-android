package com.clickwise.nutria.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clickwise.nutria.R
import com.clickwise.nutria.ui.theme.Accent
import com.clickwise.nutria.ui.theme.Background
import com.clickwise.nutria.ui.theme.BackgroundTop
import com.clickwise.nutria.ui.theme.NutrIATheme
import com.clickwise.nutria.ui.theme.TextSecondary

@Composable
fun LoginScreen(
    busy: Boolean,
    error: String?,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String) -> Unit,
    onModeChange: () -> Unit,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    // Sin rememberSaveable: la contraseña no debe guardarse en el estado de la actividad.
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val ready = !busy && email.isNotBlank() && password.isNotEmpty()
    val submit = { if (ready) (if (creating) onRegister else onLogin)(email, password) }
    val action = if (creating) "Crear cuenta" else "Entrar"

    Surface(color = Color.Transparent, contentColor = Color.White) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BackgroundTop, Background))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                // safeDrawing incluye el teclado.
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_leaf), null, Modifier.size(40.dp), tint = Accent)
                    Spacer(Modifier.width(8.dp))
                    Text("NutrIA", fontSize = 36.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentType = ContentType.Username + ContentType.EmailAddress
                    },
                    label = { Text("Correo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentType = if (creating) ContentType.NewPassword else ContentType.Password
                    },
                    label = { Text("Contraseña") },
                    supportingText = if (creating) {
                        { Text("6 caracteres o más, con mayúscula, minúscula, número y símbolo.") }
                    } else {
                        null
                    },
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Ocultar" else "Mostrar")
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                if (error != null) {
                    Text(
                        error,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = { submit() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    enabled = ready,
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            Modifier.size(24.dp).semantics { contentDescription = "Cargando" },
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(action, fontSize = 16.sp)
                    }
                }
                TextButton(
                    onClick = {
                        creating = !creating
                        onModeChange()
                    },
                    enabled = !busy,
                ) {
                    Text(
                        if (creating) "Ya tengo cuenta" else "Crear una cuenta nueva",
                        color = TextSecondary,
                    )
                }
                VersionText()
            }
        }
    }
}

@Preview
@Composable
private fun LoginScreenPreview() {
    NutrIATheme { LoginScreen(busy = false, error = null, onLogin = { _, _ -> }, onRegister = { _, _ -> }, onModeChange = {}) }
}
