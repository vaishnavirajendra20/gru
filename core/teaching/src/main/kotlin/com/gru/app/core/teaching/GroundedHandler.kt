package com.gru.app.core.teaching

import com.gru.app.core.model.Depth
import com.gru.app.core.model.StudyAction
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.retrieval.AnswerStyle
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.flow

/** A longer highlight would leave the model no room for the passages that answer. */
const val MOST_WORDS = 300

/** What the model is told to do for an action on selected words; the student sees the name of the action instead. */
val StudyAction.instruction: String?
    get() =
        when (this) {
            StudyAction.EXPLAIN -> "Explain this."
            StudyAction.EXPAND -> "Explain this in more detail."
            StudyAction.SHORTEN -> "Say this in fewer words."
            else -> null
        }

/** Answers a question, or an action on selected words, from the student's files. */
class GroundedHandler(
    private val answerer: GroundedAnswerer,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val request = context.request
            val words = request.text.take(mostWords(request.action)).ifBlank { null }
            val typed = request.question
            val instruction = typed ?: request.action.instruction
            if (instruction == null) {
                emit(ActionEvent.NotAvailable(request.action))
                return@flow
            }
            // An instruction says nothing about where to look, so the words are searched for, under their heading.
            val search = words?.takeIf { typed == null }?.let { listOfNotNull(request.section, it).joinToString("\n") }
            val task = TaskClassifier.classify(request.action, typed)
            val signals = request.depth?.let { context.signals.copy(level = it) } ?: context.signals
            val decision = PolicyEngine.decide(task, context.mode, typed, signals)
            val explaining = request.action == StudyAction.EXPLAIN
            // At the middle level the plain prompt answered more often than the explaining one (D-059).
            val prompt = if (explaining && decision.responseDepth != Depth.INTERMEDIATE) Prompts.EXPLAIN else Prompts.GROUNDED_ANSWER
            val style = AnswerStyle(prompt, decision.guidance)
            val answer = answerer.answer(instruction, context.scope, words, search, style)
            val result =
                (answer as? GroundedResult.Answered)
                    ?.copy(why = decision.reason, check = explaining && decision.askFollowUp, strategy = decision.strategyId)
                    ?: answer
            emit(ActionEvent.Done(result, followUps(request.action, result)))
        }

    private fun followUps(
        action: StudyAction,
        result: GroundedResult,
    ) = if (result is GroundedResult.Answered && action == StudyAction.EXPLAIN) {
        listOf(StudyAction.EXPAND, StudyAction.SHORTEN)
    } else {
        emptyList()
    }
}
