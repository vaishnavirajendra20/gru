package com.gru.app.core.retrieval

private val SENTENCE_END = Regex("""(?<=[.!?])\s+|\n+""")
private val TOKEN = Regex("""\p{N}+(?:[.,]\p{N}+)*|\p{L}+""")
private val TAG = Regex("""\[C\d+]""")
private val PAGE_NAMED = Regex("""\bpage\s+(\d{1,4})\b""", RegexOption.IGNORE_CASE)

private const val LONG_WORD = 4

/** Long enough to be counted, but in any passage whatever its subject, so no sign of support. */
private val FILLER =
    (
        "that this these those which with from will each both have been were they them their there than then when " +
            "where what into also such some more most only does would could should about because"
    ).split(" ").toSet()

/** What an answer keeps after checking: [dropped] is true when a part of it was taken out. */
data class Supported(
    val text: String,
    val dropped: Boolean,
)

internal fun sentences(text: String): List<String> = text.split(SENTENCE_END).map { it.trim() }.filter { it.isNotEmpty() }

internal fun tokens(text: String): List<String> = TOKEN.findAll(text.lowercase()).map { it.value }.toList()

internal fun String.isNumber() = first().isDigit()

private val NEGATIVE = Regex("""(?<![\p{L}\d)])[-−](\d+(?:\.\d+)?)""")

private fun negatives(text: String) = NEGATIVE.findAll(text).map { it.groupValues[1] }.toSet()

private fun mostly(
    words: List<String>,
    source: Set<String>,
) = words.count { it in source } * 2 >= words.size

/**
 * Keeps only the sentences the cited passages support (plan T3.9.2): at least half of a sentence's longer words are
 * in them, every number in it is in them or in the question, and a page it names is a cited one (T3.9.5). Null when
 * nothing is left. It catches invented values and other subjects, not a wrong statement made of the file's own words.
 */
internal fun supported(
    answer: String,
    cited: List<String>,
    pages: Set<Int>,
    question: String,
): Supported? {
    val source = tokens(cited.joinToString(" ")).toSet()
    val asked = tokens(question).filter { it.isNumber() }.toSet()
    // "-4" is not supported by a passage that only says 4.
    val below = negatives(cited.joinToString(" ") + " " + question)
    // A small model can go round in circles; a sentence said again adds nothing.
    val all = sentences(answer).distinctBy { tokens(it) }
    val kept =
        all.filter { sentence ->
            val plain = sentence.replace(TAG, " ")
            val named = PAGE_NAMED.findAll(plain).map { it.groupValues[1].toInt() }.toSet()
            val words = tokens(plain.replace(PAGE_NAMED, " "))
            val long = words.filter { !it.isNumber() && it.length >= LONG_WORD }
            words.filter { it.isNumber() }.all { it in source || it in asked } &&
                below.containsAll(negatives(plain)) &&
                pages.containsAll(named) &&
                mostly(long, source) &&
                mostly(long.filterNot { it in FILLER }, source)
        }
    // A kept sentence with nothing in it, such as "Yes.", is not an answer by itself when the rest was refused.
    val dropped = kept.size < all.size
    val empty = kept.isEmpty() || (dropped && kept.all { tokens(it).none { word -> word.length >= LONG_WORD || word.isNumber() } })
    return if (empty) null else Supported(kept.joinToString(" "), dropped)
}

private fun keyWords(text: String) = tokens(text).filter { it.isNumber() || it.length >= LONG_WORD }.toSet()

/**
 * The ids to show for [answer]. A short answer such as "x = 4" gives the word check nothing to judge, so where no cited
 * passage says it word for word and another passage given to the model does, that one is cited instead. Likewise where
 * no cited passage holds all the answer's numbers and longer words and another one does.
 */
internal fun rightlyCited(
    answer: String,
    cited: List<String>,
    sources: Map<String, String>,
): List<String> {
    val said = tokens(answer.replace(TAG, " ")).joinToString(" ", " ", " ")
    val holding = sources.filterValues { said in tokens(it).joinToString(" ", " ", " ") }.keys
    if (holding.isNotEmpty()) return if (cited.any { it in holding }) cited else listOf(holding.first())
    val words = keyWords(answer.replace(TAG, " "))
    val full = sources.filterValues { words.isNotEmpty() && keyWords(it).containsAll(words) }.keys
    return if (full.isEmpty() || cited.any { it in full }) cited else listOf(full.first())
}

/**
 * The source's own sentence that best matches [answer]: what is quoted and marked on the page. It is taken from the
 * file and never from the model, so it cannot be misquoted.
 */
internal fun supportingSentence(
    answer: String,
    source: String,
): String? {
    val said = tokens(answer.replace(TAG, " ")).filter { it.isNumber() || it.length >= LONG_WORD }.toSet()
    return sentences(source).maxByOrNull { sentence -> tokens(sentence).toSet().count { it in said } }
}
