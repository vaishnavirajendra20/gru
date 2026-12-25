package com.gru.app.core.teaching

import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * A question that is a calculation is calculated, without the model (plan T6.7.1). One the rules cannot read goes to
 * [direct]. The model is not asked to put it into maths: its reading of a word problem was wrong about half the time
 * (`docs/eval-results/stage6`), and a right calculation of the wrong sum reads as an answer.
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
            if (plain != null) emit(ActionEvent.Done(result(plain))) else emitAll(direct.handle(context))
        }

    private fun result(made: Calculation) = GroundedResult.Calculated(made.answer, made.reading, byModel = !made.fromWords)
}
