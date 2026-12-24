package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.StudyAction
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.retrieval.AnswerCitation
import com.gru.app.core.retrieval.AnswerStyle
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.flow

/** A position no chunk has, so the selection is not widened with the text around another one. */
private const val SELECTION = Int.MAX_VALUE / 2

/** A rewrite works on the words themselves, so more of them are taken than for a question. */
private const val MOST_REWRITTEN = 1200

private const val SHORT_ENOUGH = 0.95

/** The most words of a selection that are used for [action]. */
fun mostWords(action: StudyAction) = if (action == StudyAction.SHORTEN || action == StudyAction.EXPAND) MOST_REWRITTEN else MOST_WORDS

/**
 * Expand and Shorten (plan Part 5.4). Both work from the selected words. A shortening that loses something, or an
 * answer that reverses its source, is not shown.
 */
class RewriteHandler(
    private val answerer: GroundedAnswerer,
    private val expand: suspend (ActionContext, words: String, style: AnswerStyle) -> GroundedResult,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val request = context.request
            val words = request.text.take(mostWords(request.action)).trim()
            val result =
                when {
                    words.isEmpty() -> GroundedResult.NotInFiles(byModel = false, emptyList())
                    request.action == StudyAction.SHORTEN -> shorten(request, words)
                    else -> expanded(context, words)
                }
            emit(ActionEvent.Done(result))
        }

    private suspend fun expanded(
        context: ActionContext,
        words: String,
    ): GroundedResult {
        val decision = PolicyEngine.decide(TaskType.CONCEPT, context.mode, null, context.signals)
        val result = expand(context, words, AnswerStyle(guidance = decision.guidance))
        if (result !is GroundedResult.Answered) return result
        return if (reverses(words, result.text)) {
            GroundedResult.Unverified(result.passages)
        } else {
            result.copy(why = "What is added to your words comes from your files and is written by AI.")
        }
    }

    private suspend fun shorten(
        request: ActionRequest,
        words: String,
    ): GroundedResult {
        val source = request.source
        val chunk = DocumentChunk(source.documentId, source.page, SELECTION, null, words)
        val selection = SearchHit(source.documentTitle, chunk, "", 1.0)
        val style = AnswerStyle(Prompts.SHORTEN)
        return when (val result = answerer.over(StudyAction.SHORTEN.instruction.orEmpty(), listOf(selection), style)) {
            is GroundedResult.Failed -> {
                result
            }

            is GroundedResult.Answered -> {
                result.takeIf { faithful(words, it.text) } ?: unchanged(selection, words)
            }

            else -> {
                unchanged(selection, words)
            }
        }
    }

    private fun faithful(
        words: String,
        shortened: String,
    ) = shortened.length < words.length * SHORT_ENOUGH && lost(words, shortened).isEmpty() && !reverses(words, shortened)

    /** The safest shortening is none: dropping sentences by rule lost facts when it was measured (D-060). */
    private fun unchanged(
        selection: SearchHit,
        words: String,
    ) = GroundedResult.Answered(words, listOf(AnswerCitation("C1", selection, words)), listOf(selection), literal = true)
}
