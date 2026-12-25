package com.gru.app.core.assessment

import com.gru.app.core.model.QuestionSource
import com.gru.app.core.model.SearchHit

private val SENTENCE_END = Regex("(?<=[.!?])\\s+")
private val JOINED = Regex(",? (?:and|whereas|while|but) (?=(?:a |an |the )?[a-z]+ (?:is|are) (?:a|an|the) )")
private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
private val DEFINITION = Regex("^(?:(?:[Aa]n?|[Tt]he) )?(.{2,70}?) (?:is|are) (?:defined as |called )?((?:a|an|the) .+?)[.]?$")
private val NOT_A_TERM = Regex("(?i)^(it|this|that|these|those|they|there|here|he|she|we|what|which|one|both)\\b.*")
private val STOP =
    (
        "the a an of to in on at is are was were be been being and or but if then than that this these those it its as by for " +
            "with from into onto when where which who whose what how why not no so such can may will would could should has " +
            "have had do does did each every any all some more most other another one two they their them there here also " +
            "because therefore only very much many body called gives given"
    ).split(' ').toSet()

private const val SHORTEST_SENTENCE = 5
private const val LONGEST_TERM_WORDS = 8

/** The words that carry meaning, with plural endings taken off so that "forces" meets "force". */
@Suppress("MagicNumber") // the shortest word kept, and the shortest one made singular
fun contentWords(text: String): List<String> =
    text
        .lowercase()
        .split(NOT_WORD)
        .filter { it.length > 2 && it !in STOP }
        .map { if (it.length > 3 && it.endsWith('s') && !it.endsWith("ss")) it.dropLast(1) else it }

/** The share of [claim]'s content words that [source] has. */
fun support(
    claim: String,
    source: String,
): Double {
    val words = contentWords(claim)
    if (words.isEmpty()) return 0.0
    val known = contentWords(source).toSet()
    return words.count { it in known }.toDouble() / words.size
}

fun sentences(text: String): List<String> =
    text
        .replace('\n', ' ')
        .split(SENTENCE_END)
        .map(String::trim)
        .filter { it.split(' ').size >= SHORTEST_SENTENCE }

private val ABOUT_THE_BOOK =
    Regex("(?i)\\b(figure|fig|table|chapter|page|exercises?|section|answers?|question|see|shown|below|above|continued)\\b")
private val SAYS_SOMETHING =
    Regex(
        "(?i)\\b(is|are|has|have|increases?|decreases?|consists|causes?|gives?|takes?|becomes?|stays?|bends?|happens?|works?|travels?)\\b",
    )

/** The sentences that state something about the subject, not about the book they are in. */
fun statements(text: String): List<String> =
    sentences(text).filter { SAYS_SOMETHING.containsMatchIn(it) && !ABOUT_THE_BOOK.containsMatchIn(it) }

/** "X is a ..." as a passage states it. */
data class Definition(
    val term: String,
    val meaning: String,
    val sentence: String,
)

fun definitions(text: String): List<Definition> =
    sentences(text).flatMap { sentence ->
        sentence.split(JOINED).mapNotNull { clause ->
            val found = DEFINITION.find(clause.trim()) ?: return@mapNotNull null
            val (term, meaning) = found.destructured
            val words = term.split(' ').size
            Definition(term.lowercase(), meaning.trimEnd('.'), sentence).takeIf {
                words <= LONGEST_TERM_WORDS && !NOT_A_TERM.matches(term) && ',' !in term
            }
        }
    }

/** Where a question comes from: the page of [hit] and the words on it. */
fun sourceOf(
    hit: SearchHit,
    quote: String,
) = QuestionSource(hit.chunk.documentId, hit.documentTitle, hit.chunk.page, quote)
