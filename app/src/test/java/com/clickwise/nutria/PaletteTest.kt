package com.clickwise.nutria

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.clickwise.nutria.ui.theme.ExtraColor
import com.clickwise.nutria.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun contrast(light: Color, dark: Color) = (light.luminance() + 0.05f) / (dark.luminance() + 0.05f)

    @Test
    fun everyHourHasItsOwnReadableColor() {
        val palettes = List(24) { Palette(it) }
        assertEquals(24, palettes.map { it.accent }.toSet().size)
        palettes.forEachIndexed { hour, it ->
            val pairs = listOf(
                it.accent to it.background, it.accent to it.card, it.textSecondary to it.card,
                it.textSecondary to it.backgroundTop, Color.White to it.backgroundTop, ExtraColor to it.card,
            )
            pairs.forEachIndexed { i, (light, dark) ->
                val value = contrast(light, dark)
                assertTrue("hora $hour, par $i: $value", value >= 4.5f)
            }
        }
    }
}
