package com.gru.app.ui.common

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * What Material's colours have no name for. [success] is for bars and marks, the container pair for words.
 * Attention is the theme's tertiary, and what is wrong is its error.
 */
data class StatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
)

val LocalStatusColors = staticCompositionLocalOf<StatusColors> { error("No status colours: use GruTheme") }
