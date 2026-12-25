package com.gru.app.core.teaching

import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * A statement the student is checking ("I think ...") is looked at for a mistake first (plan Part 5.6). Working that
 * can be calculated is judged by calculation; the rest by the model, and only when nothing seems wrong, or the request
 * is of another kind, does [direct] answer.
 */
class MisconceptionHandler(
    private val direct: ActionHandler,
    private val diagnoser: Diagnoser,
    private val recorder: MisconceptionRecorder,
    private val find: suspend (ActionContext, statement: String) -> List<SearchHit>,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val result = diagnosed(context)
            if (result == null) emitAll(direct.handle(context)) else emit(ActionEvent.Done(result))
        }

    private suspend fun diagnosed(context: ActionContext): GroundedResult? {
        val request = context.request
        val statement = request.question.orEmpty()
        val task = TaskClassifier.classify(request.action, statement)
        if (request.action != StudyAction.ASK || task != TaskType.MISCONCEPTION) return null
        val verdict = WorkingCheck.check(statement, statement)
        if (verdict is Verdict.Wrong) {
            recorder.record(request.source.documentId, verdict.finding, true)
            return GroundedResult.Diagnosed(verdict.finding)
        }
        return when (val made = diagnoser.diagnose(statement, find(context, statement))) {
            is Diagnosis.Found -> {
                recorder.record(request.source.documentId, made.finding, false)
                GroundedResult.Diagnosed(made.finding, made.source)
            }

            is Diagnosis.Unsure -> {
                GroundedResult.Diagnosed(null, question = made.question)
            }

            Diagnosis.NothingWrong -> {
                null
            }
        }
    }
}
