package com.gru.app.feature.reader

import com.gru.app.core.retrieval.GroundedResult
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
    /** The reply as it is being written. It is unchecked, and is dropped when the turn ends. */
    val draft: String = "",
    val result: GroundedResult? = null,
    val stopped: Boolean = false,
) {
    val running get() = result == null && !stopped
}

/** Each question is answered on its own from the open file; earlier turns are not sent to the model. */
class ReaderChat(
    private val scope: CoroutineScope,
    private val answer: suspend (question: String, onDraft: (String) -> Unit) -> GroundedResult,
) {
    private val mutable = MutableStateFlow(emptyList<ChatTurn>())
    val turns: StateFlow<List<ChatTurn>> = mutable.asStateFlow()
    private var job: Job? = null

    private val running get() = mutable.value.lastOrNull()?.running == true

    fun ask(question: String) {
        if (question.isBlank() || running) return
        mutable.update { it + ChatTurn(question.trim()) }
        run(question.trim())
    }

    fun stop() {
        if (!running) return
        job?.cancel()
        change { it.copy(draft = "", stopped = true) }
    }

    /** Asks the last question again. */
    fun retry() {
        val last = mutable.value.lastOrNull() ?: return
        if (last.running) return
        change { ChatTurn(it.question) }
        run(last.question)
    }

    private fun run(question: String) {
        val previous = job
        job =
            scope.launch {
                // A stopped reply must have let go of the model first.
                previous?.join()
                val result = answer(question) { draft -> change { if (it.running) it.copy(draft = draft) else it } }
                change { it.copy(draft = "", result = result) }
            }
    }

    private fun change(edit: (ChatTurn) -> ChatTurn) = mutable.update { it.dropLast(1) + edit(it.last()) }
}
