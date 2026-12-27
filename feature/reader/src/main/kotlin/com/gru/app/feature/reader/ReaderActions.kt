package com.gru.app.feature.reader

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.StudyAction
import com.gru.app.core.teaching.instruction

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

/** Actions that make something instead of answering, and what the chat says was asked. */
private val MADE =
    mapOf(StudyAction.TEST to "Ask me questions about this.", StudyAction.VISUALIZE to "Draw this as a diagram.")

/** Puts an action chosen on the page into the chat, which carries it out through the dispatcher. */
class ChatDispatcher(
    private val chat: ReaderChat,
    private val handles: (StudyAction) -> Boolean = { it.instruction != null },
) {
    fun dispatch(request: ActionRequest) {
        val instruction = request.action.instruction ?: MADE[request.action]
        when {
            request.action == StudyAction.ASK -> {
                chat.attach(request.text)
                chat.wantQuestion()
            }

            instruction == null || !handles(request.action) -> {
                chat.unavailable(request.action, request.text)
            }

            else -> {
                chat.act(request, instruction)
            }
        }
    }
}
