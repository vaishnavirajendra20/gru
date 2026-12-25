package com.gru.app.core.assessment

private val CATCH_ALL = Regex("(?i)\\b(all|none|both|neither) of (the|these)\\b|^(both )?[a-d] and [a-d]$")
private val SPACES = Regex("\\s+")
private const val FEWEST_OPTIONS = 3
private const val MOST_OPTIONS = 5
private const val LENGTH_BIAS = 2.0
private const val SHORT_ENOUGH = 20

/** What gives a multiple-choice question away or makes it unsound (T7.2.2); empty when nothing does. */
fun mcqProblems(
    question: String,
    options: List<String>,
    correct: Int,
): List<String> {
    val plain =
        options.map {
            it
                .lowercase()
                .replace(SPACES, " ")
                .trim()
                .trimEnd('.')
        }
    if (correct !in options.indices) return listOf("\"correct\" does not point at an option")
    return buildList {
        if (options.size !in FEWEST_OPTIONS..MOST_OPTIONS) add("give four options")
        if (plain.distinct().size != plain.size || plain.any(String::isEmpty)) add("the options must all differ")
        if (options.any { CATCH_ALL.containsMatchIn(it) }) add("do not use \"all of the above\" or the like")
        val others = plain.filterIndexed { index, _ -> index != correct }.map { it.length }.average()
        val long = plain[correct].length
        if (long > SHORT_ENOUGH && long > LENGTH_BIAS * others) add("the right option is much longer than the others")
        if (plain[correct].length > 2 && plain[correct] in question.lowercase()) add("the question contains its own answer")
    }
}
