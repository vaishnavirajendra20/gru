package com.gru.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Gru's own look (UX spec 8): warm paper, a terracotta accent and book-like headings. The same on every device.

private val LightPrimary = Color(0xFF96461B)
private val LightOnPrimary = Color(0xFFFFFFFF)
private val LightPrimaryContainer = Color(0xFFFFDBC8)
private val LightOnPrimaryContainer = Color(0xFF361000)
private val LightInversePrimary = Color(0xFFFFB68F)
private val LightSecondary = Color(0xFF6F5B40)
private val LightOnSecondary = Color(0xFFFFFFFF)
private val LightSecondaryContainer = Color(0xFFF9DEBB)
private val LightOnSecondaryContainer = Color(0xFF271904)
private val LightTertiary = Color(0xFF2F6660)
private val LightOnTertiary = Color(0xFFFFFFFF)
private val LightTertiaryContainer = Color(0xFFC2EBE3)
private val LightOnTertiaryContainer = Color(0xFF00201D)
private val LightBackground = Color(0xFFFFF8F1)
private val LightOnBackground = Color(0xFF221A14)
private val LightSurface = Color(0xFFFFF8F1)
private val LightOnSurface = Color(0xFF221A14)
private val LightSurfaceVariant = Color(0xFFF2E2D5)
private val LightOnSurfaceVariant = Color(0xFF52443A)
private val LightSurfaceTint = Color(0xFF96461B)
private val LightInverseSurface = Color(0xFF382E28)
private val LightInverseOnSurface = Color(0xFFFFEDE3)
private val LightSurfaceDim = Color(0xFFE6D8CD)
private val LightSurfaceBright = Color(0xFFFFF8F1)
private val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
private val LightSurfaceContainerLow = Color(0xFFFEF1E7)
private val LightSurfaceContainer = Color(0xFFF9EBE0)
private val LightSurfaceContainerHigh = Color(0xFFF4E5DA)
private val LightSurfaceContainerHighest = Color(0xFFEFE0D3)
private val LightOutline = Color(0xFF847468)
private val LightOutlineVariant = Color(0xFFD7C3B5)
private val LightError = Color(0xFFBA1A1A)
private val LightOnError = Color(0xFFFFFFFF)
private val LightErrorContainer = Color(0xFFFFDAD6)
private val LightOnErrorContainer = Color(0xFF410002)

private val DarkPrimary = Color(0xFFFFB68F)
private val DarkOnPrimary = Color(0xFF572000)
private val DarkPrimaryContainer = Color(0xFF773204)
private val DarkOnPrimaryContainer = Color(0xFFFFDBC8)
private val DarkInversePrimary = Color(0xFF96461B)
private val DarkSecondary = Color(0xFFDCC3A1)
private val DarkOnSecondary = Color(0xFF3D2E16)
private val DarkSecondaryContainer = Color(0xFF55442A)
private val DarkOnSecondaryContainer = Color(0xFFF9DEBB)
private val DarkTertiary = Color(0xFFA6CFC7)
private val DarkOnTertiary = Color(0xFF0C3732)
private val DarkTertiaryContainer = Color(0xFF164E48)
private val DarkOnTertiaryContainer = Color(0xFFC2EBE3)
private val DarkBackground = Color(0xFF19120D)
private val DarkOnBackground = Color(0xFFEFE0D6)
private val DarkSurface = Color(0xFF19120D)
private val DarkOnSurface = Color(0xFFEFE0D6)
private val DarkSurfaceVariant = Color(0xFF52443A)
private val DarkOnSurfaceVariant = Color(0xFFD7C3B5)
private val DarkSurfaceTint = Color(0xFFFFB68F)
private val DarkInverseSurface = Color(0xFFEFE0D6)
private val DarkInverseOnSurface = Color(0xFF382E28)
private val DarkSurfaceDim = Color(0xFF19120D)
private val DarkSurfaceBright = Color(0xFF413731)
private val DarkSurfaceContainerLowest = Color(0xFF140D08)
private val DarkSurfaceContainerLow = Color(0xFF221A14)
private val DarkSurfaceContainer = Color(0xFF261E18)
private val DarkSurfaceContainerHigh = Color(0xFF312822)
private val DarkSurfaceContainerHighest = Color(0xFF3C332C)
private val DarkOutline = Color(0xFF9F8D81)
private val DarkOutlineVariant = Color(0xFF52443A)
private val DarkError = Color(0xFFFFB4AB)
private val DarkOnError = Color(0xFF690005)
private val DarkErrorContainer = Color(0xFF93000A)
private val DarkOnErrorContainer = Color(0xFFFFDAD6)

/** The colours by day: cream paper and brown ink. */
internal val WarmLight =
    lightColorScheme(
        primary = LightPrimary,
        onPrimary = LightOnPrimary,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        inversePrimary = LightInversePrimary,
        secondary = LightSecondary,
        onSecondary = LightOnSecondary,
        secondaryContainer = LightSecondaryContainer,
        onSecondaryContainer = LightOnSecondaryContainer,
        tertiary = LightTertiary,
        onTertiary = LightOnTertiary,
        tertiaryContainer = LightTertiaryContainer,
        onTertiaryContainer = LightOnTertiaryContainer,
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceTint = LightSurfaceTint,
        inverseSurface = LightInverseSurface,
        inverseOnSurface = LightInverseOnSurface,
        surfaceDim = LightSurfaceDim,
        surfaceBright = LightSurfaceBright,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = LightError,
        onError = LightOnError,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer,
    )

/** The colours by night: warm charcoal, never pure black. */
internal val WarmDark =
    darkColorScheme(
        primary = DarkPrimary,
        onPrimary = DarkOnPrimary,
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        inversePrimary = DarkInversePrimary,
        secondary = DarkSecondary,
        onSecondary = DarkOnSecondary,
        secondaryContainer = DarkSecondaryContainer,
        onSecondaryContainer = DarkOnSecondaryContainer,
        tertiary = DarkTertiary,
        onTertiary = DarkOnTertiary,
        tertiaryContainer = DarkTertiaryContainer,
        onTertiaryContainer = DarkOnTertiaryContainer,
        background = DarkBackground,
        onBackground = DarkOnBackground,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceTint = DarkSurfaceTint,
        inverseSurface = DarkInverseSurface,
        inverseOnSurface = DarkInverseOnSurface,
        surfaceDim = DarkSurfaceDim,
        surfaceBright = DarkSurfaceBright,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkError,
        onError = DarkOnError,
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer,
    )

internal val SoftShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

private fun TextStyle.heading() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)

/** Headings in the system's serif, like a book; everything read at length stays in the plain face. */
internal val BookTypography =
    Typography().run {
        copy(
            displayLarge = displayLarge.heading(),
            displayMedium = displayMedium.heading(),
            displaySmall = displaySmall.heading(),
            headlineLarge = headlineLarge.heading(),
            headlineMedium = headlineMedium.heading(),
            headlineSmall = headlineSmall.heading(),
            titleLarge = titleLarge.heading(),
            titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
    }
