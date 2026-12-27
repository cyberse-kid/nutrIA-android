package com.clickwise.nutria.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.time.LocalTime

/** Colores de la app a una [hour] del día: cada hora tiene un tono propio, muy distinto del de la anterior. */
class Palette(hour: Int) {
    // De 240° a 167,5° pasando por el rojo: se salta el azul de [ExtraColor].
    private val hue = (240 + hour * 7 % 24 * 12.5f) % 360

    val background = Color.hsl(hue, 0.45f, 0.035f)
    val accent = Color.hsl(hue, 0.8f, 0.7f)
    val backgroundTop = Color.hsl(hue, 0.75f, 0.17f)
    val card = Color.hsl(hue, 0.43f, 0.09f)
    val cardBorder = Color.hsl(hue, 0.45f, 0.22f)
    val track = Color.hsl(hue, 0.4f, 0.18f)
    val textSecondary = Color.hsl(hue, 0.28f, 0.75f)
}

/** Es estado de Compose: al cambiarla se repinta todo lo que usa estos colores. */
var palette by mutableStateOf(Palette(LocalTime.now().hour))

val Background get() = palette.background
val Accent get() = palette.accent
val BackgroundTop get() = palette.backgroundTop
val Card get() = palette.card
val CardBorder get() = palette.cardBorder
val Track get() = palette.track
val TextSecondary get() = palette.textSecondary

val ProteinColor = Color(0xFFE06C6C)
val CarbsColor = Color(0xFFE8894A)
val FatColor = Color(0xFFF5D547)

/** Calorías ganadas con pasos y ejercicios. */
val ExtraColor = Color(0xFF4FA3FF)
