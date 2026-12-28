package com.gru.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gru.app.ui.common.Inter
import com.gru.app.ui.common.StatusColors

// Gru's own look (D-129): a calm blue study workspace in Inter. The same on every device.

/** The colours by day: white surfaces on pale grey, dark ink, blue for what can be done. */
internal val GruLight =
    lightColorScheme(
        primary = Color(0xFF2563EB),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCE7FD),
        onPrimaryContainer = Color(0xFF10285E),
        inversePrimary = Color(0xFF93B4FF),
        secondary = Color(0xFF475569),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDBE6FD),
        onSecondaryContainer = Color(0xFF1E3A8A),
        tertiary = Color(0xFFB45309),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFEF3C7),
        onTertiaryContainer = Color(0xFF78350F),
        background = Color(0xFFF6F7F9),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFEEF0F4),
        onSurfaceVariant = Color(0xFF475569),
        surfaceTint = Color(0xFF2563EB),
        inverseSurface = Color(0xFF1F2937),
        inverseOnSurface = Color(0xFFF9FAFB),
        surfaceDim = Color(0xFFE5E7EB),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFF1F5F9),
        outline = Color(0xFF808A9D),
        outlineVariant = Color(0xFFE5E7EB),
        error = Color(0xFFDC2626),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D),
    )

/** The colours by night: blue-black. The label on the blue is dark, to be readable. */
internal val GruDark =
    darkColorScheme(
        primary = Color(0xFF3B82F6),
        onPrimary = Color(0xFF0B0E14),
        primaryContainer = Color(0xFF1E2A44),
        onPrimaryContainer = Color(0xFFDBE6FF),
        inversePrimary = Color(0xFF1D4ED8),
        secondary = Color(0xFF9AA4B2),
        onSecondary = Color(0xFF0B0E14),
        secondaryContainer = Color(0xFF1E2A44),
        onSecondaryContainer = Color(0xFFDBE6FF),
        tertiary = Color(0xFFFBBF24),
        onTertiary = Color(0xFF0B0E14),
        tertiaryContainer = Color(0xFF3A2A08),
        onTertiaryContainer = Color(0xFFFDE68A),
        background = Color(0xFF0B0E14),
        onBackground = Color(0xFFE5E9F0),
        surface = Color(0xFF12151C),
        onSurface = Color(0xFFE5E9F0),
        surfaceVariant = Color(0xFF1B1F29),
        onSurfaceVariant = Color(0xFF9AA4B2),
        surfaceTint = Color(0xFF3B82F6),
        inverseSurface = Color(0xFFE5E9F0),
        inverseOnSurface = Color(0xFF12151C),
        surfaceDim = Color(0xFF0B0E14),
        surfaceBright = Color(0xFF2A303C),
        surfaceContainerLowest = Color(0xFF12151C),
        surfaceContainerLow = Color(0xFF12151C),
        surfaceContainer = Color(0xFF161A22),
        surfaceContainerHigh = Color(0xFF1A1E27),
        surfaceContainerHighest = Color(0xFF191D26),
        outline = Color(0xFF6B768A),
        outlineVariant = Color(0xFF232833),
        error = Color(0xFFEF4444),
        onError = Color(0xFF0B0E14),
        errorContainer = Color(0xFF450A0A),
        onErrorContainer = Color(0xFFFECACA),
    )

internal val LightStatus =
    StatusColors(
        success = Color(0xFF16A34A),
        successContainer = Color(0xFFDCFCE7),
        onSuccessContainer = Color(0xFF14532D),
    )

internal val DarkStatus =
    StatusColors(
        success = Color(0xFF22C55E),
        successContainer = Color(0xFF0F2E1B),
        onSuccessContainer = Color(0xFFBBF7D0),
    )

internal val SoftShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
    )

private fun TextStyle.inter(
    size: Int,
    line: Int,
    weight: FontWeight,
): TextStyle {
    val points: TextUnit = size.sp
    return copy(fontFamily = Inter, fontSize = points, lineHeight = line.sp, fontWeight = weight)
}

/** One face for everything, told apart by size and weight. */
internal val StudyTypography =
    Typography().run {
        copy(
            displayLarge = displayLarge.inter(48, 56, FontWeight.Bold),
            displayMedium = displayMedium.inter(40, 48, FontWeight.Bold),
            displaySmall = displaySmall.inter(32, 40, FontWeight.Bold),
            headlineLarge = headlineLarge.inter(28, 36, FontWeight.Bold),
            headlineMedium = headlineMedium.inter(26, 32, FontWeight.Bold),
            headlineSmall = headlineSmall.inter(22, 28, FontWeight.SemiBold),
            titleLarge = titleLarge.inter(19, 26, FontWeight.SemiBold),
            titleMedium = titleMedium.inter(16, 22, FontWeight.SemiBold),
            titleSmall = titleSmall.inter(14, 20, FontWeight.SemiBold),
            bodyLarge = bodyLarge.inter(15, 23, FontWeight.Normal),
            bodyMedium = bodyMedium.inter(14, 21, FontWeight.Normal),
            bodySmall = bodySmall.inter(12, 17, FontWeight.Normal),
            labelLarge = labelLarge.inter(14, 20, FontWeight.Medium),
            labelMedium = labelMedium.inter(12, 16, FontWeight.Medium),
            labelSmall = labelSmall.inter(11, 16, FontWeight.Medium),
        )
    }
