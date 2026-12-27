package com.clickwise.nutria.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private fun nutriaColors() = darkColorScheme(
    primary = Accent,
    onPrimary = Background,
    background = Background,
    onBackground = Color.White,
    surface = Card,
    onSurface = Color.White,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = Card,
    outline = CardBorder,
    outlineVariant = CardBorder,
)

@Composable
fun NutrIATheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = nutriaColors(), typography = Typography, content = content)
}
