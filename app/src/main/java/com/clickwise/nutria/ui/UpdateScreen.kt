package com.clickwise.nutria.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clickwise.nutria.BuildConfig
import com.clickwise.nutria.R
import com.clickwise.nutria.Update
import com.clickwise.nutria.ui.theme.Accent
import com.clickwise.nutria.ui.theme.Background
import com.clickwise.nutria.ui.theme.BackgroundTop
import com.clickwise.nutria.ui.theme.NutrIATheme
import com.clickwise.nutria.ui.theme.TextSecondary
import com.clickwise.nutria.ui.theme.Track

@Composable
fun UpdateScreen(update: Update, onInstall: () -> Unit, onRetry: () -> Unit) {
    LaunchedEffect(update) {
        if (update is Update.Ready && update.autoInstall) {
            update.autoInstall = false
            onInstall()
        }
    }

    Surface(color = Color.Transparent, contentColor = Color.White) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BackgroundTop, Background))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(painterResource(R.drawable.ic_leaf), null, Modifier.size(56.dp), tint = Accent)
                Text(
                    "Actualizando NutrIA",
                    Modifier.semantics { heading() },
                    fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
                Text("Hay una versión nueva. Tus datos no se borran.", textAlign = TextAlign.Center)
                when (update) {
                    is Update.Downloading -> {
                        val bar = Modifier.fillMaxWidth().semantics { contentDescription = "Descarga" }
                        val percent = update.percent
                        if (percent == null) {
                            LinearProgressIndicator(bar, trackColor = Track)
                        } else {
                            LinearProgressIndicator({ percent / 100f }, bar, trackColor = Track, drawStopIndicator = {})
                            Text("$percent %", color = TextSecondary)
                        }
                    }
                    is Update.Ready -> {
                        Message("Pulsa Actualizar en la ventana de Android")
                        MainAction("Instalar", onInstall)
                    }
                    is Update.Failed -> {
                        Message("No se pudo descargar la actualización. Comprueba tu conexión e inténtalo de nuevo.")
                        MainAction("Reintentar", onRetry)
                    }
                }
                Text(
                    "La primera vez, Android te pedirá permitir que NutrIA instale aplicaciones",
                    color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center)
}

@Composable
private fun MainAction(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(text, fontSize = 16.sp)
    }
}

/** Versión instalada, para saber cuál se está probando. */
@Composable
internal fun VersionText() {
    Text("Versión ${BuildConfig.VERSION_NAME}", color = TextSecondary, fontSize = 12.sp)
}

@Preview
@Composable
private fun UpdateScreenPreview() {
    NutrIATheme { UpdateScreen(Update.Downloading(2, 40), onInstall = {}, onRetry = {}) }
}
