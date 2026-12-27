package com.gru.app.core.teaching

import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.AnswerCitation
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.flow

private const val MOST_PARTS = 6
private const val MOST_PASSAGES_A_PART = 4
private const val ASKED = "What do these passages say? Give the main points in one or two sentences."

private const val SAMPLED = "This is drawn from a few passages of each part, not from every page."

/** The most passages read for one summary. */
const val MOST_SUMMARY_PASSAGES = 400

/**
 * Summarises a file in steps (plan T5.1.2): each part is summarised from its own passages and cited, and the parts are
 * set out in order. The whole file is never put in one request.
 */
class SummaryHandler(
    private val passages: suspend (ActionContext) -> List<SearchHit>,
    private val summarize: suspend (question: String, List<SearchHit>) -> GroundedResult,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val all = passages(context)
            val parts = parts(all)
            // Said outright, so that a summary of a few passages is not taken for one of every page.
            val sampled = all.size >= MOST_SUMMARY_PASSAGES || parts.sumOf { it.size } < all.size
            val made = mutableListOf<Pair<List<SearchHit>, GroundedResult.Answered>>()
            var failed: GroundedResult.Failed? = null
            var done = 0
            // Without a model the other parts would fail in the same way, so a first failure ends it.
            while (done < parts.size && (failed == null || made.isNotEmpty())) {
                when (val result = summarize(ASKED, parts[done])) {
                    is GroundedResult.Answered -> made += parts[done] to result
                    is GroundedResult.Failed -> failed = result
                    else -> Unit
                }
                done++
                emit(ActionEvent.Progress(done, parts.size))
            }
            val result =
                when {
                    made.isNotEmpty() -> together(made, complete = made.size == parts.size, sampled)
                    parts.isEmpty() -> GroundedResult.NotInFiles(byModel = false, emptyList())
                    else -> failed ?: GroundedResult.Unverified(parts.flatten())
                }
            emit(ActionEvent.Done(result))
        }

    /** By outermost heading; a file without headings, or with too many, is cut into runs of equal length. */
    private fun parts(all: List<SearchHit>): List<List<SearchHit>> {
        if (all.isEmpty()) return emptyList()
        val headed =
            all
                .groupBy { it.chunk.sectionPath.substringBefore(" > ") }
                .values
                .toList()
        val runs = headed.takeIf { it.size in 2..MOST_PARTS } ?: all.chunked((all.size + MOST_PARTS - 1) / MOST_PARTS)
        return runs.map { spread(it) }
    }

    /** A few passages from across the part, the first always among them. */
    private fun spread(part: List<SearchHit>) =
        if (part.size <= MOST_PASSAGES_A_PART) {
            part
        } else {
            List(MOST_PASSAGES_A_PART) { part[it * part.size / MOST_PASSAGES_A_PART] }
        }

    private fun together(
        made: List<Pair<List<SearchHit>, GroundedResult.Answered>>,
        complete: Boolean,
        sampled: Boolean,
    ): GroundedResult.Answered {
        val citations = mutableListOf<AnswerCitation>()
        val lines =
            made.map { (_, answer) ->
                val first = citations.size
                citations += answer.citations.mapIndexed { i, cited -> cited.copy(id = "C${first + i + 1}") }
                val pages =
                    answer.citations
                        .map { it.hit.chunk.page }
                        .distinct()
                        .sorted()
                "${answer.text} (p. ${pages.joinToString(", ")})"
            }
        return GroundedResult.Answered(
            (lines + listOfNotNull(SAMPLED.takeIf { sampled })).joinToString("\n\n"),
            citations,
            made.flatMap { it.first },
            partial = !complete || made.any { it.second.partial },
        )
    }
}
