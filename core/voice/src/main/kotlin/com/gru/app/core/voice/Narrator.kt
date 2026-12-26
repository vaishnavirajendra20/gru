package com.gru.app.core.voice

import com.gru.app.core.aiapi.SpeechEvent
import com.gru.app.core.aiapi.SpeechSynthesisProvider
import com.gru.app.core.aiapi.VoiceId
import com.gru.app.core.model.AppError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is being read aloud: [word] is the part of [text] being said now. */
data class Narration(
    val id: String,
    val text: String,
    val word: IntRange? = null,
    val paused: Boolean = false,
    val failed: AppError? = null,
)

/** The one voice of the app (plan T9.9.1): a new reading replaces the old, and listening silences it. */
class Narrator(
    private val provider: SpeechSynthesisProvider,
    private val scope: CoroutineScope,
) {
    private val current = MutableStateFlow<Narration?>(null)
    val state: StateFlow<Narration?> = current.asStateFlow()

    private var job: Job? = null
    private var last: Pair<String, String>? = null

    var rate = 1f
    var voice: VoiceId? = null

    suspend fun voices(): List<VoiceId> = provider.voices()

    /** [shown] is what is on screen; [id] says which button it came from. */
    fun speak(
        id: String,
        shown: String,
    ) {
        val text = SpeechText.prepare(shown)
        stop()
        if (text.isEmpty()) return
        last = id to shown
        current.value = Narration(id, text)
        job =
            scope.launch {
                provider.speak(text, voice, rate).collect { event ->
                    when (event) {
                        is SpeechEvent.Word -> current.update { it?.copy(word = event.range) }
                        is SpeechEvent.Failed -> current.update { it?.copy(failed = event.error, word = null) }
                        SpeechEvent.Interrupted -> current.update { it?.copy(paused = true) }
                        SpeechEvent.Finished -> current.value = null
                        SpeechEvent.Started -> Unit
                    }
                }
            }
    }

    fun repeat() {
        last?.let { (id, shown) -> speak(id, shown) }
    }

    fun pause() {
        if (current.value?.paused != false) return
        provider.pause()
        current.update { it?.copy(paused = true) }
    }

    fun resume() {
        if (current.value?.paused != true) return
        current.update { it?.copy(paused = false) }
        provider.resume()
    }

    fun stop() {
        job?.cancel()
        provider.stop()
        current.value = null
    }
}
