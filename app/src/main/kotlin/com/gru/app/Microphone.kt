package com.gru.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.gru.app.feature.voice.R
import com.gru.app.feature.voice.ReadAloudBar
import com.gru.app.feature.voice.VoiceInput
import com.gru.app.feature.diagram.LocalMic as DiagramMic
import com.gru.app.feature.diagram.LocalSpeaker as DiagramSpeaker
import com.gru.app.feature.reader.LocalMic as ReaderMic
import com.gru.app.feature.reader.LocalSpeaker as ReaderSpeaker
import com.gru.app.feature.tutor.LocalMic as TutorMic
import com.gru.app.feature.tutor.LocalSpeaker as TutorSpeaker

/** Puts listening and reading aloud into the screens, which know nothing of how either is done. */
@Composable
internal fun WithMicrophone(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        TutorMic provides { onText -> VoiceInput("tutor", onText) },
        ReaderMic provides { onText -> VoiceInput("reader", onText) },
        DiagramMic provides { onText -> VoiceInput("diagram", onText) },
        TutorSpeaker provides { text, _ -> ReadAloudBar(text) },
        ReaderSpeaker provides { text, page -> ReadAloudBar(text, if (page) R.string.voice_read_page else R.string.voice_read) },
        DiagramSpeaker provides { text, _ -> ReadAloudBar(text) },
        content = content,
    )
}
