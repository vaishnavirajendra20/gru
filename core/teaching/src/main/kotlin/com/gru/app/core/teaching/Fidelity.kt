package com.gru.app.core.teaching

private val NUMBER = Regex("""\d+(?:[.,]\d+)*""")
private val FORMULA = Regex("""[\p{L}\p{N})\]]+(?:\s*[=^]\s*[\p{L}\p{N}(\[-]+)(?:\s*[=^+*/-]\s*[\p{L}\p{N}()\[\]]+)*""")
private val WORD = Regex("""[\p{L}]+(?:['’]t)?""")
private val NEGATIONS = setOf("not", "no", "never", "cannot", "neither", "nor", "without")
private val LIMITS = setOf("only", "unless", "except", "if", "always", "constant", "least", "most", "approximately")
private val SENTENCE_END = Regex("""(?<=[.!?])\s+""")
private const val TERM_LENGTH = 7
private const val SAME_CLAIM = 0.6
private const val CLAIM_WORD = 4

private fun words(text: String) = WORD.findAll(text.lowercase()).map { it.value }.toList()

private fun negations(text: String) = words(text).count { it in NEGATIONS || it.endsWith("n't") || it.endsWith("n’t") }

private fun squeeze(text: String) = text.filterNot(Char::isWhitespace).lowercase()

internal fun sentencesOf(text: String) = text.trim().split(SENTENCE_END).filter(String::isNotBlank)

/**
 * What [shortened] lost of [source] (plan T5.4.3): numbers, formulas, conditions, negations, or most of the longer
 * terms. Empty when nothing checkable was lost, which does not prove the meaning was kept.
 */
fun lost(
    source: String,
    shortened: String,
): List<String> {
    val said = words(shortened).toSet()
    val numbers = NUMBER.findAll(shortened).map { it.value }.toSet()
    val missing = mutableListOf<String>()
    missing += NUMBER.findAll(source).map { it.value }.filterNot { it in numbers }
    val squeezed = squeeze(shortened)
    missing += FORMULA.findAll(source).map { it.value }.filterNot { squeeze(it) in squeezed }
    missing += words(source).filter { it in LIMITS && it !in said }
    if (negations(source) > 0 && negations(shortened) == 0) missing += "not"
    val terms = words(source).filter { it.length >= TERM_LENGTH }.toSet()
    if (terms.count { it in said } * 2 < terms.size) missing += "terms"
    return missing.distinct()
}

/**
 * Whether a sentence of [answer] says nearly what a sentence of [source] says but with the "not" added or taken away.
 * It catches that one kind of contradiction only.
 */
fun reverses(
    source: String,
    answer: String,
): Boolean {
    val claims = sentencesOf(source).map { it to words(it).filter { word -> word.length >= CLAIM_WORD }.toSet() }
    return sentencesOf(answer).any { sentence ->
        val said = words(sentence).filter { it.length >= CLAIM_WORD }.toSet()
        val nearest = claims.maxByOrNull { (_, held) -> said.count { it in held } } ?: return@any false
        val shared = said.count { it in nearest.second }
        said.isNotEmpty() && shared >= said.size * SAME_CLAIM && (negations(sentence) % 2) != (negations(nearest.first) % 2)
    }
}
