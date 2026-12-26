package com.gru.app.feature.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.aiapi.VoiceId
import com.gru.app.core.voice.Narrator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SpeakerViewModel
    @Inject
    constructor(
        private val narrator: Narrator,
    ) : ViewModel() {
        val state = narrator.state

        private val found = MutableStateFlow(emptyList<VoiceId>())
        val voices: StateFlow<List<VoiceId>> = found.asStateFlow()

        var rate by narrator::rate

        fun speak(
            id: String,
            text: String,
        ) {
            narrator.speak(id, text)
            if (found.value.isEmpty()) viewModelScope.launch { found.value = narrator.voices() }
        }

        fun choose(voice: VoiceId) {
            narrator.voice = voice
        }

        fun pause() = narrator.pause()

        fun resume() = narrator.resume()

        fun stop() = narrator.stop()
    }
