package com.gru.app

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.gru.app.ui.theme.HighContrastDark
import com.gru.app.ui.theme.HighContrastLight
import org.junit.Assert.assertEquals
import org.junit.Test

/** The high-contrast themes keep every pair of colour and text above 7 to 1, which is above the 4.5 asked. */
class ContrastTest {
    private fun ratio(
        one: Color,
        other: Color,
    ): Float {
        val light = maxOf(one.luminance(), other.luminance())
        val dark = minOf(one.luminance(), other.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun weak(scheme: ColorScheme) =
        with(scheme) {
            mapOf(
                "background" to (onBackground to background),
                "surface" to (onSurface to surface),
                "surfaceVariant" to (onSurfaceVariant to surfaceVariant),
                "card" to (onSurface to surfaceContainerHighest),
                "primary" to (onPrimary to primary),
                "text button" to (primary to surface),
                "primaryContainer" to (onPrimaryContainer to primaryContainer),
                "secondaryContainer" to (onSecondaryContainer to secondaryContainer),
                "error" to (error to surface),
            ).filterValues { (text, behind) -> ratio(text, behind) < 7f }.keys
        }

    @Test
    fun highContrastIsHighContrast() {
        assertEquals(emptySet<String>(), weak(HighContrastLight))
        assertEquals(emptySet<String>(), weak(HighContrastDark))
    }
}
