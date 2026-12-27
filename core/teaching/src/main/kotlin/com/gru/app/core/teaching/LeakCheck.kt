package com.gru.app.core.teaching

// A sign belongs to its number when it is written against it: "-4", but not the "- 4" of "2x - 4".
private val NUMBER = Regex("""(?:(?<![\p{L}\d)])-)?\d+(?:\.\d+)?""")

// Powers and coefficients belong to a formula, such as b^2 - 4ac; they are not results.
private val PART_OF_FORMULA = Regex("""\^\s*\d+|\d+(?=\p{L})|[²³]""")

private val ASSIGNED = Regex("""(?<![\p{L}\d])\p{L}\s*=\s*-?\s*\d+(?:\.\d+)?(?![\d\p{L}])""")

// An answer given in words rather than as an equation.
private val STATED = Regex("""(?i)\banswer (?:is|=)\s*(-?\s*\d+(?:\.\d+)?)""")

private val SET_NEGATIVE = Regex("""=\s*[-−]\s*""")

internal fun numbers(text: String) = NUMBER.findAll(text.replace(SET_NEGATIVE, "=-").replace('−', '-')).map { it.value }.toList()

private fun squeeze(text: String) = text.filterNot(Char::isWhitespace).lowercase()

/**
 * Whether [text] holds a result [problem] does not: a new number, or a letter given a value. Strict, for the early
 * hints, which have no need of either (plan T5.5.3). Numbers written out as words are not seen.
 */
fun addsResults(
    text: String,
    problem: String,
): Boolean {
    val given = numbers(problem).toSet()
    val said = squeeze(problem)
    val assigned = ASSIGNED.findAll(text).any { squeeze(it.value) !in said }
    return assigned || numbers(text.replace(PART_OF_FORMULA, " ")).any { it !in given }
}

/**
 * The value a worked [solution] ends at: the last one set equal to something, else the last number [problem] did not
 * have. Null when there is none to tell.
 */
fun finalValue(
    problem: String,
    solution: String,
): String? {
    val given = numbers(problem).toSet()
    val last = (ASSIGNED.findAll(solution) + STATED.findAll(solution)).maxByOrNull { it.range.first }
    val set = last?.let { numbers(it.value).lastOrNull() }
    return set ?: numbers(solution.replace(PART_OF_FORMULA, " ")).lastOrNull { it !in given }
}

/** Whether [text] gives [value] away, where [problem] did not already hold it as a result. */
fun gives(
    text: String,
    value: String,
    problem: String,
): Boolean {
    val assigned = ASSIGNED.findAll(text).any { numbers(it.value).lastOrNull() == value && squeeze(it.value) !in squeeze(problem) }
    return assigned || (value !in numbers(problem) && value in numbers(text))
}
