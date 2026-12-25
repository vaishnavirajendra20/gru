package com.gru.app.feature.notebook

import com.gru.app.core.model.Latex
import com.gru.app.core.retrieval.AnswerCitation
import com.gru.app.core.retrieval.GroundedResult

private fun sources(citations: List<AnswerCitation>) =
    citations
        .map { "${it.hit.documentTitle}, p. ${it.hit.chunk.page}" }
        .distinct()
        .joinToString("\n")

/** The words of a result, with where they come from; empty for a result that only says something went wrong. */
internal fun plain(result: GroundedResult): String {
    val (text, citations) =
        when (result) {
            is GroundedResult.Answered -> {
                result.text to result.citations
            }

            is GroundedResult.Guided -> {
                listOfNotNull(result.text, result.practice).joinToString("\n\n") to result.citations
            }

            is GroundedResult.Calculated -> {
                "${result.answer}\n${result.reading}" to emptyList()
            }

            is GroundedResult.Diagnosed -> {
                listOfNotNull(result.finding?.evidence, result.question).joinToString("\n") to listOfNotNull(result.citation)
            }

            else -> {
                return ""
            }
        }
    return listOf(Latex.readable(text), sources(citations)).filter { it.isNotBlank() }.joinToString("\n\n")
}
