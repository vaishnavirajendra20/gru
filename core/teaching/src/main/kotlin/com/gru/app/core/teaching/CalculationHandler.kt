package com.gru.app.core.teaching

import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * A question that is a calculation is calculated, without the model (plan T6.7.1). One the rules cannot read goes to
 * [direct]; only when the files do not answer it either is the model asked to put it into maths.
 */
class CalculationHandler(
    private val direct: ActionHandler,
    private val calculator: Calculator,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val question =
                context.request.question
                    .orEmpty()
                    .trim()
            val asked = context.request.action == StudyAction.ASK && question.isNotEmpty()
            val plain = if (asked) calculator.calculate(question) else null
            if (plain != null) {
                emit(ActionEvent.Done(result(plain)))
            } else if (!asked) {
                emitAll(direct.handle(context))
            } else {
                direct.handle(context).collect { event ->
                    val unanswered = event is ActionEvent.Done && unanswered(event.result)
                    val read = if (unanswered) calculator.calculate(question, modelMayRead = true) else null
                    emit(read?.let { ActionEvent.Done(result(it)) } ?: event)
                }
            }
        }

    private fun unanswered(result: GroundedResult) = result is GroundedResult.NotInFiles || result is GroundedResult.Unverified

    private fun result(made: Calculation) = GroundedResult.Calculated(made.answer, made.reading, byModel = !made.fromWords)
}
