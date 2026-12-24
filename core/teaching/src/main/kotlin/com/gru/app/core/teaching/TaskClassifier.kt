package com.gru.app.core.teaching

import com.gru.app.core.model.StudyAction

/** What kind of help is being asked for (plan T5.2.1). */
enum class TaskType {
    FACTUAL,
    CONCEPT,
    PROBLEM_SOLVING,
    PROCEDURE,
    MISCONCEPTION,
    EXAM_HELP,
    REVISION,
    META_LEARNING,
    ;

    /** Whether there is a solution to lead up to rather than give at once. */
    val solvable get() = this == PROBLEM_SOLVING || this == PROCEDURE
}

/** Sorts requests by fixed rules; no model is asked, so the same words are always sorted the same way. */
object TaskClassifier {
    private fun rule(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

    // The first rule that matches wins.
    private val RULES =
        listOf(
            TaskType.META_LEARNING to rule("""\bhow (should|do|can) i (study|learn|remember|memori[sz]e|revise|prepare)\b"""),
            TaskType.EXAM_HELP to rule("""\b(exam|past paper|mark scheme|\d+ marks?)\b"""),
            TaskType.REVISION to rule("""\b(revise|revision|recap|quiz me|test me)\b"""),
            TaskType.MISCONCEPTION to
                rule("""^\s*(i think|is it true|so |doesn'?t|isn'?t)|\bmy (answer|working)\b|\bwhere did i go wrong\b"""),
            TaskType.PROBLEM_SOLVING to
                rule(
                    """\b(solve|calculate|work out|evaluate|simplify|factori[sz]e|differentiate|integrate|prove)\b""" +
                        """|\bfind (the |x\b|y\b)|\bhow (do|would) i start\b|\d\s*[a-z]?\s*[=+*/^]\s*[\da-z]""",
                ),
            TaskType.PROCEDURE to rule("""\bhow (do|would|can) (i|you|we)\b|\bsteps? (to|for|of)\b"""),
            TaskType.FACTUAL to rule("""^\s*(what|who|when|which|where|define|state|name|list)\b"""),
        )

    fun classify(
        action: StudyAction,
        question: String?,
    ): TaskType {
        val text = question ?: return TaskType.CONCEPT
        if (action != StudyAction.ASK) return TaskType.CONCEPT
        return RULES.firstOrNull { it.second.containsMatchIn(text) }?.first ?: TaskType.CONCEPT
    }
}
