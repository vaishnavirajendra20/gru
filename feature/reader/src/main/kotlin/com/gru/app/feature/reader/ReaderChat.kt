package com.gru.app.feature.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Depth
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.teaching.Exchange
import com.gru.app.core.teaching.MOST_RECENT
import com.gru.app.core.teaching.MOST_WORDS
import com.gru.app.core.teaching.mostWords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One question and what became of it. */
data class ChatTurn(
    val question: String,
    val result: GroundedResult? = null,
    val stopped: Boolean = false,
    /** Words of the file the question is about. */
    val about: String? = null,
    /** Set when the turn came from the selection toolbar; [question] is then what the model is told to do. */
    val action: StudyAction? = null,
    /** Only the start of the words was short enough to use. */
    val cut: Boolean = false,
    /** The whole request of an action chosen on the page; null for a typed question. */
    val request: ActionRequest? = null,
    /** Set when the turn asks for more help with the problem in [question]. */
    val help: HelpMove? = null,
    val tried: String? = null,
    /** Set when the answer was asked for again, simpler or deeper. */
    val depth: Depth? = null,
    /** Nothing can do [action] yet. */
    val unavailable: Boolean = false,
) {
    val running get() = result == null && !stopped && !unavailable
}

/** What a follow-up can point at: the last answers before the turn being answered, oldest first. */
fun List<ChatTurn>.exchanges(): List<Exchange> =
    dropLast(1)
        .mapNotNull { turn ->
            when (val result = turn.result) {
                is GroundedResult.Answered -> Exchange(turn.question, result.text, turn.request, strategy = result.strategy)
                is GroundedResult.Guided -> Exchange(turn.question, result.text, problem = turn.question, strategy = result.strategy)
                is GroundedResult.Calculated -> Exchange(turn.question, result.answer, problem = turn.question)
                else -> null
            }
        }.takeLast(MOST_RECENT)

/**
 * Each question is answered on its own from the open file. The last few answers are kept for follow-ups such as
 * "why?"; the whole transcript is never sent to the model.
 */
class ReaderChat(
    private val scope: CoroutineScope,
    /** Turns from an earlier visit to the file. */
    earlier: List<ChatTurn> = emptyList(),
    private val answer: suspend (ChatTurn) -> GroundedResult,
) {
    // A reply that was still being made when the file was left can be asked for again.
    private val mutable = MutableStateFlow(earlier.map { if (it.running) it.copy(stopped = true) else it })
    val turns: StateFlow<List<ChatTurn>> = mutable.asStateFlow()
    private var job: Job? = null

    private val attached = MutableStateFlow<String?>(null)

    /** Words of the file the next question is about (plan T4.4.4). */
    val about: StateFlow<String?> = attached.asStateFlow()

    fun attach(words: String) {
        attached.value = words.take(MOST_WORDS)
    }

    fun detach() {
        attached.value = null
    }

    /** The question being typed; kept here so that lowering the chat sheet does not lose it. */
    var draft by mutableStateOf("")

    private val asking = MutableStateFlow(false)

    /** True while the student wants to type a question and the field has not yet taken the cursor. */
    val wantsQuestion: StateFlow<Boolean> = asking.asStateFlow()

    /** [wanted] is false once the field has the cursor. */
    fun wantQuestion(wanted: Boolean = true) {
        asking.value = wanted
    }

    private val running get() = mutable.value.lastOrNull()?.running == true

    /** A typed question, or with [help] the next move on the problem it names. */
    fun ask(
        question: String,
        help: HelpMove? = null,
        tried: String? = null,
    ): Boolean {
        if (question.isBlank() || running) return false
        val words = attached.value
        detach()
        begin(ChatTurn(question.trim(), about = words, help = help, tried = tried))
        return true
    }

    /** An action on selected words. It takes the place of a reply still being made. */
    fun act(
        request: ActionRequest,
        instruction: String,
    ) {
        stop()
        val words = request.text
        val cut = words.length > mostWords(request.action)
        val about = words.take(MOST_WORDS)
        begin(ChatTurn(instruction, about = about, action = request.action, cut = cut, request = request))
    }

    /** Shows that [action] cannot be done yet. */
    fun unavailable(
        action: StudyAction,
        words: String,
    ) {
        stop()
        mutable.update { it + ChatTurn("", about = words.take(MOST_WORDS), action = action, unavailable = true) }
    }

    fun stop() {
        if (!running) return
        job?.cancel()
        change { it.copy(stopped = true) }
    }

    /**
     * Asks the last question again. With a [depth] the new answer is added below the old one (plan T5.1.3); without,
     * it takes the place of a reply that was stopped or failed.
     */
    fun retry(depth: Depth? = null) {
        val last = mutable.value.lastOrNull() ?: return
        if (last.running || last.unavailable) return
        val next = last.copy(result = null, stopped = false, depth = depth ?: last.depth)
        if (depth != null) return begin(next)
        change { next }
        run(next)
    }

    private fun begin(turn: ChatTurn) {
        mutable.update { it + turn }
        run(turn)
    }

    private fun run(turn: ChatTurn) {
        val previous = job
        job =
            scope.launch {
                // A stopped reply must have let go of the model first.
                previous?.join()
                val result = answer(turn)
                change { it.copy(result = result) }
            }
    }

    private fun change(edit: (ChatTurn) -> ChatTurn) = mutable.update { it.dropLast(1) + edit(it.last()) }
}
