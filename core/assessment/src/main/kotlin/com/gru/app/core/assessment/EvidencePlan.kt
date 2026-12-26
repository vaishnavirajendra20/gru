package com.gru.app.core.assessment

import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.TestConfig

/** A passage is worth a question when it has this many words. */
private const val ENOUGH_WORDS = 8

/**
 * The passages questions are to be written from (T7.1.2). [perQuestion] holds one for each question, spread over the
 * whole selection; [covered] of [parts] headed parts have at least one.
 */
data class EvidencePlan(
    val perQuestion: List<SearchHit>,
    val covered: Int,
    val parts: Int,
)

private fun SearchHit.part() = chunk.documentId to chunk.sectionPath.ifEmpty { chunk.heading ?: "page ${chunk.page}" }

/** Spreads [count] questions over [passages], which are in reading order: no passage twice while another is unused. */
fun planEvidence(
    passages: List<SearchHit>,
    count: Int,
): EvidencePlan {
    val usable =
        passages
            .filter {
                it.chunk.text
                    .split(' ')
                    .size >= ENOUGH_WORDS
            }.ifEmpty { passages }
    if (usable.isEmpty() || count <= 0) return EvidencePlan(emptyList(), 0, 0)
    val chosen =
        if (count < usable.size) {
            // The middle of each of [count] equal stretches, so the start and end are treated alike.
            List(count) { usable[(2 * it + 1) * usable.size / (2 * count)] }
        } else {
            List(count) { usable[it % usable.size] }
        }
    val parts = usable.map { it.part() }.distinct()
    return EvidencePlan(chosen, chosen.map { it.part() }.distinct().size, parts.size)
}

/** More than this is not read for one test. */
private const val MOST_PASSAGES = 400
private const val THREE = 3

/**
 * The evidence for [config] (T7.1.2). Each source is read on its own, so that its pages apply to it alone.
 * [passages] is the library's reading-order search.
 */
suspend fun evidence(
    config: TestConfig,
    passages: suspend (SearchFilter, Int) -> List<SearchHit>,
): EvidencePlan {
    val found =
        config.sources.flatMap { source ->
            val pages = source.first?.let { it..(source.last ?: it) }
            passages(SearchFilter(documents = setOf(source.documentId), pages = pages), MOST_PASSAGES)
        }
    return focusedPlan(found, config.questionCount, config.focus)
}

/**
 * About two questions in three from passages that name a [focus] topic, the rest spread over the others, so that
 * practice leans towards what is weak without asking only that.
 */
fun focusedPlan(
    passages: List<SearchHit>,
    count: Int,
    focus: List<String>,
): EvidencePlan {
    val (about, other) = passages.partition { hit -> focus.any { hit.chunk.text.contains(it, ignoreCase = true) } }
    if (about.isEmpty() || other.isEmpty()) return planEvidence(passages, count)
    val focused = planEvidence(about, (count * 2 + 2) / THREE)
    val rest = planEvidence(other, count - focused.perQuestion.size)
    val chosen = focused.perQuestion + rest.perQuestion
    return EvidencePlan(
        chosen,
        chosen.map { it.part() }.distinct().size,
        passages.map { it.part() }.distinct().size,
    )
}
