package com.gru.app.feature.tutor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.Role
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.batchTokens
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AskPhase { IDLE, THINKING, ANSWERING, DONE, STOPPED, FAILED }

data class AskState(
    val phase: AskPhase = AskPhase.IDLE,
    val question: String = "",
    val answer: String = "",
    val error: AppError? = null,
    val cutOff: Boolean = false,
) {
    val running get() = phase == AskPhase.THINKING || phase == AskPhase.ANSWERING
}

@HiltViewModel
class AskViewModel
    @Inject
    constructor(
        private val runner: PromptRunner,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(AskState())
        val state: StateFlow<AskState> = mutable.asStateFlow()
        private var job: Job? = null

        fun send(question: String) {
            if (question.isBlank() || mutable.value.running) return
            mutable.value = AskState(AskPhase.THINKING, question)
            val spec = PromptSpec(Prompts.TUTOR_BASIC, listOf(ChatMessage(Role.USER, question)), MAX_ANSWER_TOKENS)
            job = viewModelScope.launch { runner.run(spec).batchTokens(FRAME_MS).collect(::show) }
        }

        /** Keeps what was written so far. Leaving the screen cancels through [viewModelScope] without this. */
        fun stop() {
            if (!mutable.value.running) return
            job?.cancel()
            mutable.update { it.copy(phase = AskPhase.STOPPED) }
        }

        fun retry() = send(mutable.value.question)

        private fun show(event: GenerationEvent) {
            mutable.update {
                when (event) {
                    is GenerationEvent.Token -> {
                        it.copy(phase = AskPhase.ANSWERING, answer = it.answer + event.text)
                    }

                    is GenerationEvent.Metrics -> {
                        it
                    }

                    is GenerationEvent.Completed -> {
                        it.copy(phase = AskPhase.DONE, cutOff = event.reason == CompletionReason.MAX_TOKENS)
                    }

                    is GenerationEvent.Failed -> {
                        it.copy(phase = AskPhase.FAILED, error = event.error)
                    }
                }
            }
        }

        private companion object {
            const val MAX_ANSWER_TOKENS = 512

            /** Two 60 Hz frames: smooth to read without redrawing for every token. */
            const val FRAME_MS = 32L
        }
    }
