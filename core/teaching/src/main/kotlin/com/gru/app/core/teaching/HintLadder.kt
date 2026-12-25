package com.gru.app.core.teaching

private val STEP_END = Regex("""(?<=[.!?;])\s+|,\s+(?=then\b)|\s+(?=and then\b)|\n+""")

// A number that is neither a power nor the number in front of a letter.
private val CONSTANT = Regex("""(?<![\^\d.\p{L}])\d{1,6}(?![\d.\p{L}])""")

/** The words of the help that needs no model (plan T5.5.3): one question at a time, and nothing worked out. */
internal object HintLadder {
    fun understand(problem: String): String {
        val given =
            Regex("""\d+(?:\.\d+)?""")
                .findAll(problem)
                .map { it.value }
                .distinct()
                .joinToString(", ")
        val from = if (given.isEmpty()) "" else " The numbers you are given are $given."
        return when (Subject.of(problem)) {
            Subject.MATHS -> "Start with what is asked.$from In your own words, what do you have to find?"
            Subject.PHYSICS -> "Picture it first.$from Sketch it: what do you know, in what units, and what is asked?"
            Subject.CHEMISTRY -> "Start with the substances.$from What reacts or forms, and which amount in moles is asked about?"
        }
    }

    fun recall(sentence: String?) =
        if (sentence == null) {
            "Which rule or formula does this need? Find it in your file and say what each part stands for."
        } else {
            "Your file says: \u201c$sentence\u201d How does that apply here?"
        }

    const val STRATEGY = "Choose the rule that links what you are given to what you want. What would your first step be?"

    const val FIRST_STEP = "Do only the first step of that rule and write it down. What do you get?"

    const val GUIDED = "Carry the rule through one step at a time, checking each line. What do you get at the end?"

    fun steps(solution: String) = solution.split(STEP_END).map(String::trim).filter(String::isNotEmpty)

    /** The first step alone, when it does not give the answer away. */
    fun partial(
        problem: String,
        solution: String,
    ): String {
        val value = finalValue(problem, solution)
        val steps = steps(solution)
        val first = steps.firstOrNull()
        val safe = first != null && value != null && !gives(first, value, problem)
        return if (steps.size < 2 || !safe) {
            FIRST_STEP
        } else {
            "The first step: $first What comes next?"
        }
    }

    /** Every step up to the one that reaches the answer. */
    fun guided(
        problem: String,
        solution: String,
    ): String {
        val value = finalValue(problem, solution) ?: return GUIDED
        val before = steps(solution).takeWhile { !gives(it, value, problem) }
        return if (before.isEmpty()) GUIDED else "${before.joinToString(" ")} Now finish it: what is the last step?"
    }

    /**
     * The same problem with its constants doubled, to be tried alone (plan T5.5.5). Null when there is none to change.
     */
    fun similar(problem: String): String? {
        val changed = CONSTANT.replace(problem) { (it.value.toInt() * 2).toString() }
        return changed.takeIf { it != problem }
    }
}
