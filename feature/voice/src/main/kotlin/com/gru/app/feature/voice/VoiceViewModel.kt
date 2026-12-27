package com.gru.app.feature.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.aiapi.SpeechRecognitionProvider
import com.gru.app.core.aiapi.TranscriptEvent
import com.gru.app.core.model.AppError
import com.gru.app.core.voice.MicRecorder
import com.gru.app.core.voice.MicUnavailable
import com.gru.app.core.voice.Narrator
import com.gru.app.core.voice.VoiceCommand
import com.gru.app.core.voice.VoiceCommands
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

sealed interface VoiceState {
    data object Idle : VoiceState

    data object Listening : VoiceState

    /** Turning what was heard into words. */
    data object Working : VoiceState

    data class Heard(
        val text: String,
        val unsure: List<String>,
        /** Handed on already; a turn of the screen must not hand it on again. */
        val taken: Boolean = false,
    ) : VoiceState

    data class Problem(
        val message: Int,
    ) : VoiceState
}

/** One question box's microphone. What is heard is handed back for the student to check; it is never sent by itself. */
@HiltViewModel
class VoiceViewModel
    @Inject
    constructor(
        private val recognizer: SpeechRecognitionProvider,
        private val narrator: Narrator,
    ) : ViewModel() {
        private val current = MutableStateFlow<VoiceState>(VoiceState.Idle)
        val state: StateFlow<VoiceState> = current.asStateFlow()

        private val recorder = MicRecorder()
        private val finished = AtomicBoolean()
        private var job: Job? = null

        fun start() {
            job?.cancel()
            // Speaking over it silences it (plan T9.9.1), and it is not heard back by the microphone.
            narrator.stop()
            finished.set(false)
            current.value = VoiceState.Working
            job =
                viewModelScope.launch {
                    val audio =
                        recorder
                            .record { finished.get() }
                            .onStart { current.value = VoiceState.Listening }
                    recognizer
                        .transcribe(audio)
                        .catch { error ->
                            if (error !is MicUnavailable && error !is SecurityException) throw error
                            current.value = VoiceState.Problem(R.string.voice_no_mic)
                        }.collect(::receive)
                }
        }

        /** Stops listening; what was said is then read. */
        fun stop() {
            if (current.value != VoiceState.Listening) return
            finished.set(true)
            current.value = VoiceState.Working
        }

        /** Throws away what is being listened to, for example when the app is left. */
        fun cancel() {
            job?.cancel()
            current.value = VoiceState.Idle
        }

        fun denied() {
            current.value = VoiceState.Problem(R.string.voice_denied)
        }

        fun taken() {
            val heard = current.value as? VoiceState.Heard ?: return
            current.value = heard.copy(taken = true)
        }

        private fun receive(event: TranscriptEvent) {
            current.value =
                when (event) {
                    is TranscriptEvent.Partial -> {
                        VoiceState.Working
                    }

                    is TranscriptEvent.Final -> {
                        val text = event.text.raw
                        when {
                            text.isBlank() -> {
                                VoiceState.Problem(R.string.voice_nothing)
                            }

                            // "Say that again" is about the voice, so it is carried out here and nothing is handed on.
                            VoiceCommands.parse(text) == VoiceCommand.REPEAT -> {
                                narrator.repeat()
                                VoiceState.Idle
                            }

                            else -> {
                                VoiceState.Heard(text, event.unsure)
                            }
                        }
                    }

                    is TranscriptEvent.Failed -> {
                        val missing = event.error == AppError.ModelMissing
                        VoiceState.Problem(if (missing) R.string.voice_no_model else R.string.voice_failed)
                    }
                }
        }
    }
