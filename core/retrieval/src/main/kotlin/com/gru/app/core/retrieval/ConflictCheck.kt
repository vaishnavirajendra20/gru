package com.gru.app.core.retrieval

// Words that carry no claim; leaving them out lets two wordings of one sentence be compared.
private val FILLER = "a an and are as at be by for from in is it its of on or that the this to was were with do does did".split(' ').toSet()
private val NEGATIONS = setOf("not", "no", "never", "cannot")

private const val FEWEST_WORDS = 3

/** Two sentences from different passages that say different things about the same thing. */
data class Conflict(
    val firstId: String,
    val first: String,
    val secondId: String,
    val second: String,
)

private class Statement(
    val id: String,
    val sentence: String,
    tokens: List<String>,
) {
    val words = tokens.filterNot { it.isNumber() || it in FILLER || it in NEGATIONS }.toSet()
    val numbers = tokens.filter { it.isNumber() }.toSet()
    val negated = tokens.any { it in NEGATIONS }

    fun contradicts(other: Statement): Boolean =
        id != other.id && words.size >= FEWEST_WORDS && words == other.words &&
            (negated != other.negated || oneNumberDiffers(other))

    /** Two worked examples differ in several numbers; sources that disagree differ in one. */
    private fun oneNumberDiffers(other: Statement) = (numbers - other.numbers).size == 1 && (other.numbers - numbers).size == 1
}

/**
 * Finds sources that disagree about what was asked (plan T3.9.3). It is deliberately narrow: the two sentences must
 * use the same words and differ in a number or a "not". A disagreement worded differently is not found, and a wrong
 * warning is unlikely.
 */
object ConflictCheck {
    fun find(
        question: String,
        sources: List<Pair<String, String>>,
    ): Conflict? {
        val asked = tokens(question).filterNot { it in FILLER }.toSet()
        val statements =
            sources
                .flatMap { (id, text) -> sentences(text).map { Statement(id, it, tokens(it)) } }
                .filter { statement -> statement.words.any { it in asked } }
        return statements.firstNotNullOfOrNull { one ->
            statements.firstOrNull { one.contradicts(it) }?.let { Conflict(one.id, one.sentence, it.id, it.sentence) }
        }
    }
}
