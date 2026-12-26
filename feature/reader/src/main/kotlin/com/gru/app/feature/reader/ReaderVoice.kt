package com.gru.app.feature.reader

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Depth
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.voice.VoiceCommand
import com.gru.app.core.voice.VoiceCommands
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What is said into the reader's chat (plan Part 9.8): an order is carried out with what is selected, or else the page
 * in view; anything else goes into the question box, with the selected words when it points at them.
 */
class ReaderVoice(
    private val scope: CoroutineScope,
    private val chat: ReaderChat,
    private val actions: ChatDispatcher,
    private val selected: () -> Selection?,
    /** The page in view, as words that can be acted on. */
    private val page: suspend () -> Pair<SourceRef, String>,
) {
    fun heard(said: String) {
        when (val command = VoiceCommands.parse(said)) {
            null -> type(said)
            VoiceCommand.EXPLAIN -> act(StudyAction.EXPLAIN)
            VoiceCommand.SUMMARIZE -> act(StudyAction.SUMMARIZE)
            VoiceCommand.TEST_ME -> act(StudyAction.TEST)
            else -> follow(command)
        }
    }

    /** What "read aloud" reads when no answer is meant. */
    suspend fun reading(): String = selected()?.text ?: page().second

    private fun follow(command: VoiceCommand) {
        when (command) {
            VoiceCommand.SIMPLER -> {
                chat.retry(Depth.BEGINNER)
            }

            VoiceCommand.DEEPER -> {
                chat.retry(Depth.ADVANCED)
            }

            VoiceCommand.NEXT_STEP -> {
                nextStep()
            }

            VoiceCommand.SEND -> {
                chat.ask(chat.draft)
                chat.draft = ""
            }

            VoiceCommand.STOP -> {
                chat.stop()
            }

            else -> {}
        }
    }

    private fun type(said: String) {
        chat.draft = listOf(chat.draft, said).filter(String::isNotBlank).joinToString(" ")
        val words = selected()?.text
        if (words != null && VoiceCommands.pointsHere(said)) chat.attach(words)
    }

    private fun nextStep() {
        val last = chat.turns.value.lastOrNull() ?: return
        if (last.result is GroundedResult.Guided) chat.ask(last.question, HelpMove.NEXT) else type("What is the next step?")
    }

    private fun act(action: StudyAction) {
        val selection = selected()
        scope.launch {
            val request =
                if (selection != null) {
                    ActionRequest(action, selection.source, selection.text, selection.surrounding)
                } else {
                    val (source, words) = page()
                    ActionRequest(action, source, words, words)
                }
            if (request.text.isNotBlank()) actions.dispatch(request)
        }
    }
}
