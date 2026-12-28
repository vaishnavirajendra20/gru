package com.gru.app.feature.tutor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.memory.ContextBuilder
import com.gru.app.core.memory.SessionManager
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.Role
import com.gru.app.core.model.SafetyKind
import com.gru.app.core.model.SessionSummary
import com.gru.app.core.model.StoredMessage
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.reliability.batchTokens
import com.gru.app.core.safety.ReplyCheck
import com.gru.app.core.safety.SafetyCheck
import com.gru.app.core.teaching.SafetyClassifier
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class AskPhase { IDLE, THINKING, ANSWERING, DONE, STOPPED, FAILED }

/** [answer] is the reply being written; once saved it moves into [messages]. */
data class AskState(
    val phase: AskPhase = AskPhase.IDLE,
    val conversations: List<Conversation> = emptyList(),
    val conversationId: String? = null,
    val messages: List<StoredMessage> = emptyList(),
    val earlier: SessionSummary? = null,
    val answer: String = "",
    /** Who is writing [answer]; see [StoredMessage.source]. */
    val source: String? = null,
    val error: AppError? = null,
    val cutOff: Boolean = false,
    /** Set when the last message got a built-in reply (safety rules): the model was not asked. */
    val safety: SafetyKind? = null,
) {
    val running get() = phase == AskPhase.THINKING || phase == AskPhase.ANSWERING

    val canRetry
        get() =
            !running &&
                conversationId != null &&
                (phase == AskPhase.FAILED || phase == AskPhase.STOPPED || messages.lastOrNull()?.role == Role.USER)
}

@HiltViewModel
class AskViewModel
    @Inject
    constructor(
        private val runner: PromptRunner,
        private val sessions: SessionManager,
        private val context: ContextBuilder,
        generator: StructuredGenerator,
    ) : ViewModel() {
        private val classifier = SafetyClassifier(generator)

        private val mutable = MutableStateFlow(AskState())
        val state: StateFlow<AskState> = mutable.asStateFlow()

        /** The one thing in progress: a reply, or opening or clearing a conversation. */
        private var job: Job? = null

        init {
            // Carry on where the student left off.
            job = viewModelScope.launch { show(sessions.conversations().firstOrNull()?.id) }
        }

        /** False when the question was not taken, so that it is not thrown away. */
        fun send(question: String): Boolean {
            if (question.isBlank() || mutable.value.running) return false
            // Neither stored nor sent to the model (safety rules, section 3).
            val safety = SafetyCheck.classify(question)
            if (safety != null) {
                mutable.update { it.copy(phase = AskPhase.DONE, safety = safety, error = null) }
                return true
            }
            val previous = job
            mutable.update { it.copy(phase = AskPhase.THINKING, error = null, cutOff = false, safety = null) }
            job =
                viewModelScope.launch {
                    previous?.join()
                    // Wording the rules cannot judge gets the model's second look before anything is kept.
                    if (classifier.doubtful(question) && classifier.distressed(question)) {
                        mutable.update { it.copy(phase = AskPhase.DONE, safety = SafetyKind.SUPPORT) }
                        return@launch
                    }
                    val id = mutable.value.conversationId ?: sessions.start(question).id
                    sessions.add(id, Role.USER, question)
                    reply(id)
                }
            return true
        }

        /** Keeps what was written so far. */
        fun stop() {
            if (!mutable.value.running) return
            job?.cancel()
            mutable.update { it.copy(phase = AskPhase.STOPPED) }
        }

        fun retry() {
            val id = mutable.value.conversationId ?: return
            if (mutable.value.running) return
            val previous = job
            mutable.update { it.copy(phase = AskPhase.THINKING, error = null, cutOff = false) }
            job =
                viewModelScope.launch {
                    previous?.join()
                    sessions.dropLastReply(id)
                    reply(id)
                }
        }

        /** Null starts an empty conversation; it is stored once something is asked. */
        fun open(conversationId: String?) {
            stop()
            val previous = job
            job =
                viewModelScope.launch {
                    previous?.join()
                    show(conversationId)
                }
        }

        fun clear() {
            val id = mutable.value.conversationId ?: return
            stop()
            val previous = job
            job =
                viewModelScope.launch {
                    previous?.join()
                    sessions.clear(id)
                    show(null)
                }
        }

        suspend fun exportText(): String? = mutable.value.conversationId?.let { sessions.export(it) }

        private suspend fun show(conversationId: String?) {
            val session = conversationId?.let { sessions.session(it) }
            mutable.value =
                AskState(
                    conversations = sessions.conversations(),
                    conversationId = conversationId,
                    messages = session?.messages.orEmpty(),
                    earlier = session?.earlier,
                )
        }

        private suspend fun reply(id: String) {
            try {
                refresh(id)
                val prompt = context.build(id, Prompts.TUTOR_BASIC, MAX_ANSWER_TOKENS)
                mutable.update { it.copy(earlier = prompt.earlier) }
                val spec = PromptSpec(Prompts.TUTOR_BASIC, prompt.turns, MAX_ANSWER_TOKENS)
                runner
                    .run(spec)
                    .batchTokens(FRAME_MS)
                    .takeWhile(::fit)
                    .collect(::receive)
            } finally {
                // Also after Stop or leaving the screen: what was written is kept.
                withContext(NonCancellable) {
                    val written = mutable.value.answer
                    if (written.isNotBlank()) sessions.add(id, Role.ASSISTANT, written, mutable.value.source)
                    refresh(id)
                }
            }
        }

        private suspend fun refresh(id: String) {
            val session = sessions.session(id)
            val all = sessions.conversations()
            mutable.update {
                it.copy(
                    conversations = all,
                    conversationId = id,
                    messages = session.messages,
                    earlier = session.earlier,
                    answer = "",
                    source = null,
                )
            }
        }

        /** False, which stops the model, once the reply holds something a young student should not read. */
        private fun fit(event: GenerationEvent): Boolean {
            if (event !is GenerationEvent.Token || !ReplyCheck.unfit(mutable.value.answer + event.text)) return true
            // Emptied before it is saved, so that none of it is kept.
            mutable.update { it.copy(phase = AskPhase.DONE, answer = "", safety = SafetyKind.UNSUITABLE_REPLY) }
            return false
        }

        private fun receive(event: GenerationEvent) {
            mutable.update {
                when (event) {
                    is GenerationEvent.Token -> {
                        it.copy(phase = AskPhase.ANSWERING, answer = it.answer + event.text)
                    }

                    is GenerationEvent.AnsweredBy -> {
                        it.copy(source = event.cloud ?: StoredMessage.ON_DEVICE_FALLBACK)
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
