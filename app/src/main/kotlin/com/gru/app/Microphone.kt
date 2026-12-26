package com.gru.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.gru.app.feature.voice.VoiceInput
import com.gru.app.feature.diagram.LocalMic as DiagramMic
import com.gru.app.feature.reader.LocalMic as ReaderMic
import com.gru.app.feature.tutor.LocalMic as TutorMic

/** Puts the microphone into each question box; the screens themselves know nothing of how listening is done. */
@Composable
internal fun WithMicrophone(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        TutorMic provides { onText -> VoiceInput("tutor", onText) },
        ReaderMic provides { onText -> VoiceInput("reader", onText) },
        DiagramMic provides { onText -> VoiceInput("diagram", onText) },
        content = content,
    )
}
