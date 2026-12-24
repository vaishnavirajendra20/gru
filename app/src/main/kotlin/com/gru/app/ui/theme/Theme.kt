package com.gru.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme()
private val DarkColors = darkColorScheme()

/** Light/dark Material 3 theme. Dynamic colour is used where the platform supports it. */
@Composable
fun GruTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    widerSpacing: Boolean = false,
    dyslexiaFont: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors =
        when {
            highContrast && darkTheme -> HighContrastDark
            highContrast -> HighContrastLight
            dynamic && darkTheme -> dynamicDarkColorScheme(context)
            dynamic -> dynamicLightColorScheme(context)
            darkTheme -> DarkColors
            else -> LightColors
        }
    val spaced = if (widerSpacing) Typography().spaced() else Typography()
    val type = if (dyslexiaFont) spaced.inFamily(Dyslexic) else spaced
    MaterialTheme(colorScheme = colors, typography = type) {
        CompositionLocalProvider(LocalRippleThemeConfiguration provides StrongFocus, content = content)
    }
}
