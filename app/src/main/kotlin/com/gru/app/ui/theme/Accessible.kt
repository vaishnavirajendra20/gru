package com.gru.app.ui.theme

import androidx.compose.material3.RippleThemeConfiguration
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.gru.app.R

private const val LINES = 1.25f
private val LETTERS = 0.06.em

private val Ink = Color.Black
private val Paper = Color.White
private val Blue = Color(0xFF002E8A)
private val PaleBlue = Color(0xFFD6E3FF)
private val Red = Color(0xFF8C0009)
private val Yellow = Color(0xFFFFE16B)
private val Night = Color(0xFF00184A)
private val PaleRed = Color(0xFFFFB4AB)

/** The ring round whatever the keyboard is on, plain enough to be seen at a glance (UX spec 6.3). */
internal val StrongFocus =
    RippleThemeConfiguration(
        RippleThemeConfiguration.Focus.InsetRing(
            outerStrokeInset = 0.dp,
            outerStrokeWidth = 3.dp,
            innerStrokeInset = 3.dp,
            innerStrokeWidth = 2.dp,
        ),
    )

internal val HighContrastLight =
    lightColorScheme(
        primary = Blue,
        onPrimary = Paper,
        primaryContainer = PaleBlue,
        onPrimaryContainer = Ink,
        secondary = Blue,
        onSecondary = Paper,
        secondaryContainer = PaleBlue,
        onSecondaryContainer = Ink,
        background = Paper,
        onBackground = Ink,
        surface = Paper,
        onSurface = Ink,
        surfaceVariant = Paper,
        onSurfaceVariant = Ink,
        surfaceContainerLowest = Paper,
        surfaceContainerLow = Paper,
        surfaceContainer = Paper,
        surfaceContainerHigh = Paper,
        surfaceContainerHighest = PaleBlue,
        outline = Ink,
        outlineVariant = Ink,
        error = Red,
        onError = Paper,
        inverseSurface = Ink,
        inverseOnSurface = Paper,
        inversePrimary = Yellow,
    )

internal val HighContrastDark =
    darkColorScheme(
        primary = Yellow,
        onPrimary = Ink,
        primaryContainer = Night,
        onPrimaryContainer = Paper,
        secondary = Yellow,
        onSecondary = Ink,
        secondaryContainer = Night,
        onSecondaryContainer = Paper,
        background = Ink,
        onBackground = Paper,
        surface = Ink,
        onSurface = Paper,
        surfaceVariant = Ink,
        onSurfaceVariant = Paper,
        surfaceContainerLowest = Ink,
        surfaceContainerLow = Ink,
        surfaceContainer = Ink,
        surfaceContainerHigh = Ink,
        surfaceContainerHighest = Night,
        outline = Paper,
        outlineVariant = Paper,
        error = PaleRed,
        onError = Ink,
        inverseSurface = Paper,
        inverseOnSurface = Ink,
        inversePrimary = Blue,
    )

/** OpenDyslexic (SIL Open Font License; the licence is in assets/licences). */
internal val Dyslexic =
    FontFamily(
        Font(R.font.opendyslexic_regular, FontWeight.Normal),
        Font(R.font.opendyslexic_bold, FontWeight.Bold),
    )

private fun TextStyle.spaced() = copy(letterSpacing = LETTERS, lineHeight = lineHeight * LINES)

/** Every text style changed by [change]. */
private fun Typography.each(change: (TextStyle) -> TextStyle) =
    Typography(
        displayLarge = change(displayLarge),
        displayMedium = change(displayMedium),
        displaySmall = change(displaySmall),
        headlineLarge = change(headlineLarge),
        headlineMedium = change(headlineMedium),
        headlineSmall = change(headlineSmall),
        titleLarge = change(titleLarge),
        titleMedium = change(titleMedium),
        titleSmall = change(titleSmall),
        bodyLarge = change(bodyLarge),
        bodyMedium = change(bodyMedium),
        bodySmall = change(bodySmall),
        labelLarge = change(labelLarge),
        labelMedium = change(labelMedium),
        labelSmall = change(labelSmall),
    )

/** Every text style with more room between letters and between lines (UX spec 7). */
internal fun Typography.spaced() = each { it.spaced() }

internal fun Typography.inFamily(family: FontFamily) = each { it.copy(fontFamily = family) }
