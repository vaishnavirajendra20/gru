package com.gru.app.feature.reader

import com.gru.app.core.model.ActionDispatcher
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.StudyAction

/** The request made by choosing [action] on [selection] (plan T4.5.2). */
internal fun actionRequest(
    action: StudyAction,
    selection: Selection,
    sections: List<DocumentSection>,
) = ActionRequest(
    action = action,
    source = selection.source,
    text = selection.text,
    surrounding = selection.surrounding,
    section = sections.lastOrNull { it.startPage <= selection.page }?.title,
)

/** What the model is told to do; the student sees the name of the action instead. Null when nothing can do it yet. */
private val StudyAction.instruction: String?
    get() =
        when (this) {
            StudyAction.EXPLAIN -> "Explain this."
            StudyAction.EXPAND -> "Explain this in more detail."
            StudyAction.SHORTEN -> "Say this in fewer words."
            StudyAction.ASK, StudyAction.TEST, StudyAction.VISUALIZE -> null
        }

/**
 * Stands in for the dispatcher of Part 5.1 by using the reader's chat. Tests and diagrams are made in later stages,
 * and the chat says so rather than have the model improvise one.
 */
class ChatDispatcher(
    private val chat: ReaderChat,
) : ActionDispatcher {
    override fun dispatch(request: ActionRequest) {
        val instruction = request.action.instruction
        when {
            request.action == StudyAction.ASK -> {
                chat.attach(request.text)
                chat.wantQuestion()
            }

            instruction == null -> {
                chat.unavailable(request.action, request.text)
            }

            else -> {
                chat.act(request.action, instruction, request.text)
            }
        }
    }
}
