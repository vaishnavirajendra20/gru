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
    val result: GroundedResult? = null,
    val stopped: Boolean = false,
    /** Words of the file the question is about. */
    val about: String? = null,
) {
    val running get() = result == null && !stopped
}

// A longer highlight would leave the model no room for the passages that answer.
private const val MOST_ABOUT = 300

/** Each question is answered on its own from the open file; earlier turns are not sent to the model. */
class ReaderChat(
    private val scope: CoroutineScope,
    private val answer: suspend (question: String, about: String?) -> GroundedResult,
) {
    private val mutable = MutableStateFlow(emptyList<ChatTurn>())
    val turns: StateFlow<List<ChatTurn>> = mutable.asStateFlow()
    private var job: Job? = null

    private val attached = MutableStateFlow<String?>(null)

    /** Words of the file the next question is about (plan T4.4.4). */
    val about: StateFlow<String?> = attached.asStateFlow()

    fun attach(words: String) {
        attached.value = words.take(MOST_ABOUT)
    }

    fun detach() {
        attached.value = null
    }

    private val running get() = mutable.value.lastOrNull()?.running == true

    fun ask(question: String) {
        if (question.isBlank() || running) return
        val words = attached.value
        detach()
        mutable.update { it + ChatTurn(question.trim(), about = words) }
        run(question.trim(), words)
    }

    fun stop() {
        if (!running) return
        job?.cancel()
        change { it.copy(stopped = true) }
    }

    /** Asks the last question again. */
    fun retry() {
        val last = mutable.value.lastOrNull() ?: return
        if (last.running) return
        change { ChatTurn(it.question, about = it.about) }
        run(last.question, last.about)
    }

    private fun run(
        question: String,
        about: String?,
    ) {
        val previous = job
        job =
            scope.launch {
                // A stopped reply must have let go of the model first.
                previous?.join()
                val result = answer(question, about)
                change { it.copy(result = result) }
            }
    }

    private fun change(edit: (ChatTurn) -> ChatTurn) = mutable.update { it.dropLast(1) + edit(it.last()) }
}
