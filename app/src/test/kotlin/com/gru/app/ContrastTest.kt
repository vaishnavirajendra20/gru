package com.gru.app

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.gru.app.ui.theme.GruDark
import com.gru.app.ui.theme.GruLight
import com.gru.app.ui.theme.HighContrastDark
import com.gru.app.ui.theme.HighContrastLight
import org.junit.Assert.assertEquals
import org.junit.Test

/** Everyday themes keep text at 4.5 to 1 or better (UX spec 6), and the high-contrast ones at 7 to 1. */
class ContrastTest {
    private fun ratio(
        one: Color,
        other: Color,
    ): Float {
        val light = maxOf(one.luminance(), other.luminance())
        val dark = minOf(one.luminance(), other.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun weak(
        scheme: ColorScheme,
        least: Float,
    ) = with(scheme) {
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
            "quiet text on a card" to (onSurfaceVariant to surfaceContainerHighest),
            "text button on a card" to (primary to surfaceContainerHighest),
            "tertiaryContainer" to (onTertiaryContainer to tertiaryContainer),
            "errorContainer" to (onErrorContainer to errorContainer),
            "snackbar" to (inverseOnSurface to inverseSurface),
            "snackbar action" to (inversePrimary to inverseSurface),
        ).filterValues { (text, behind) -> ratio(text, behind) < least }.keys
    }

    @Test
    fun highContrastIsHighContrast() {
        assertEquals(emptySet<String>(), weak(HighContrastLight, 7f))
        assertEquals(emptySet<String>(), weak(HighContrastDark, 7f))
    }

    @Test
    fun everydayColoursCanBeRead() {
        assertEquals(emptySet<String>(), weak(GruLight, 4.5f))
        assertEquals(emptySet<String>(), weak(GruDark, 4.5f))
    }

    /** The edge of a button or a box to type in is seen at 3 to 1. */
    @Test
    fun outlinesCanBeSeen() {
        listOf(GruLight, GruDark).forEach { assertEquals(true, ratio(it.outline, it.surface) >= 3f) }
    }
}
