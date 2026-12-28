package com.gru.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.gru.app.ui.common.LocalStatusColors

/** The Material 3 theme in Gru's colours. Wallpaper colours are not used, so the app looks the same everywhere. */
@Composable
fun GruTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    widerSpacing: Boolean = false,
    dyslexiaFont: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors =
        when {
            highContrast && darkTheme -> HighContrastDark
            highContrast -> HighContrastLight
            darkTheme -> GruDark
            else -> GruLight
        }
    val spaced = if (widerSpacing) StudyTypography.spaced() else StudyTypography
    val type = if (dyslexiaFont) spaced.inFamily(Dyslexic) else spaced
    MaterialTheme(colorScheme = colors, typography = type, shapes = SoftShapes) {
        CompositionLocalProvider(
            LocalRippleThemeConfiguration provides StrongFocus,
            LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus,
            content = content,
        )
    }
}
