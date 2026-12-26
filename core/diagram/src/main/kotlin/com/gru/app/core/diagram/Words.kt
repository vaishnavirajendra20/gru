package com.gru.app.core.diagram

private const val MAX_TERM_WORDS = 6
private const val SHORT_WORD = 3

private val ARTICLES = setOf("half", "a", "an", "the", "this", "these", "that", "its", "their", "each", "any", "one", "two", "some")

/** A term does not run past one of these. */
private val STOPS =
    (
        "is are was were be been being has have had can could will would may might must do does did " +
            "which who whom whose where when while whereas because since so if then than but or and nor " +
            "to from in on at by with without into onto over under between through for as per not only also " +
            "equals equal measured means called given found says states forms form formed contains consists " +
            "causes leads results produces releases reacts react burns holds hold share shares opposes links " +
            "moving moved multiplied divided added required needed surrounded containing orbiting sharing " +
            "attract conduct fill define defines lets let carry around inside"
    ).split(" ").toSet()

/** Words that stand for something said before, so that a term made of them alone names nothing. */
private val EMPTY = "it they them he she we you there here another other both all such".split(" ").toSet()

internal fun words(text: String): List<String> =
    text
        .split(' ')
        .map {
            it.trim(',', '.', ';', ':', '!', '?', '"', '(', ')')
        }.filter { it.isNotEmpty() }

/** The term that [text] starts with: a few words, up to the first one that cannot belong to a name. "of" may join two. */
internal fun leadingTerm(text: String): String? {
    val taken = mutableListOf<String>()
    var rest = words(text.substringBefore(',').substringBefore(':').substringBefore(" - ")).dropWhile { it.lowercase() in ARTICLES }
    while (rest.isNotEmpty() && taken.size < MAX_TERM_WORDS) {
        val word = rest.first()
        val lower = word.lowercase()
        if (lower in STOPS || lower.any { it == '=' || it == '+' }) break
        taken += word
        rest = rest.drop(1)
        if (rest.firstOrNull()?.lowercase() == "of" && taken.size < MAX_TERM_WORDS - 2) {
            val after = rest.drop(1).dropWhile { it.lowercase() in ARTICLES }
            val next = after.firstOrNull()?.lowercase()
            if (next != null && next !in STOPS) {
                taken += "of"
                rest = after
            }
        }
    }
    return tidy(taken)
}

/** The term that [text] ends with. */
internal fun trailingTerm(text: String): String? {
    val clause = text.substringAfterLast(", ").substringAfterLast(": ").substringAfterLast("; ")
    val kept = words(clause).takeLastWhile { it.lowercase() !in STOPS || it.lowercase() == "of" }
    return tidy(kept.dropWhile { it.lowercase() in ARTICLES || it.lowercase() == "of" }.takeLast(MAX_TERM_WORDS))
}

private fun tidy(words: List<String>): String? {
    val kept = words.dropWhile { it.lowercase() in ARTICLES }.dropLastWhile { it.lowercase() == "of" || it.lowercase() in ARTICLES }
    val term = kept.joinToString(" ")
    val named = term.any { it.isLetter() } && term.length > 2 && kept.any { it.lowercase() !in EMPTY }
    return term.takeIf { named && kept.first().lowercase() !in EMPTY }
}

/** "A, B and C" as the terms in it. */
internal fun listedTerms(text: String): List<String> = text.split(Regex(",\\s*|\\s+and\\s+")).mapNotNull(::leadingTerm)

/** One name for a term however it was written: lower case, the last word in the singular. */
internal fun key(term: String): String {
    val lower = words(term.lowercase()).filterNot { it == "a" || it == "an" || it == "the" }.toMutableList()
    if (lower.isEmpty()) return ""
    val last = lower.last()
    lower[lower.lastIndex] =
        when {
            last.length <= SHORT_WORD || last.endsWith("ss") || last.endsWith("is") || last.endsWith("us") -> last
            last.endsWith("ies") -> last.dropLast(SHORT_WORD) + "y"
            last.endsWith("s") -> last.dropLast(1)
            else -> last
        }
    return lower.joinToString(" ")
}

internal fun sentences(text: String): List<String> =
    text
        .replace('\n', ' ')
        .split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9(])"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }

/** A term as it is compared, so that the same idea in two places is one idea. */
fun conceptKey(term: String): String = key(term)
