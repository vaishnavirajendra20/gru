package com.gru.app.feature.diagram

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** A microphone for a question box, put in by the app; it hands back what was said. Nothing where there is none. */
val LocalMic = staticCompositionLocalOf<@Composable ((String) -> Unit) -> Unit> { {} }

/** A "read aloud" button for a piece of text, put in by the app; [page] when it is a page of the file. */
val LocalSpeaker = staticCompositionLocalOf<@Composable (String, Boolean) -> Unit> { { _, _ -> } }
