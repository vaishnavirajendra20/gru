package com.gru.app.feature.diagram

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** A microphone for a question box, put in by the app; it hands back what was said. Nothing where there is none. */
val LocalMic = staticCompositionLocalOf<@Composable ((String) -> Unit) -> Unit> { {} }
