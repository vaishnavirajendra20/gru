package com.gru.app.core.reliability

/** Names one version of a prompt file, so results can be traced to the exact wording (plan section 7.12). */
data class PromptRef(
    val id: String,
    val version: Int,
) {
    override fun toString() = "$id@$version"
}

object Prompts {
    val TUTOR_BASIC = PromptRef("tutor-basic", 2)
    val GROUNDED_ANSWER = PromptRef("grounded-answer", 1)
    val EXPLAIN = PromptRef("explain", 1)
    val SHORTEN = PromptRef("shorten", 1)
    val HINT = PromptRef("hint", 1)
    val DIAGNOSE = PromptRef("diagnose", 1)
    val SAFETY = PromptRef("safety", 1)
    val TOOL = PromptRef("tool", 1)
    val SUMMARIZE_SESSION = PromptRef("summarize-session", 1)
    val EARLIER_SUMMARY = PromptRef("earlier-summary", 1)
    val QUESTION_MCQ = PromptRef("question-mcq", 1)
    val QUESTION_SOLVE = PromptRef("question-solve", 1)
    val QUESTION_OPEN = PromptRef("question-open", 1)
    val QUESTION_SCENARIO = PromptRef("question-scenario", 1)
    val GRADE_POINT = PromptRef("grade-point", 1)
    val DIAGRAM_LINKS = PromptRef("diagram-links", 1)
    internal val REPAIR_JSON = PromptRef("repair-json", 1)
    internal val UNTRUSTED_RULE = PromptRef("untrusted-rule", 1)
    internal val FALLBACK_HINT = PromptRef("fallback-hint", 1)
    internal val FALLBACK_UNVERIFIED = PromptRef("fallback-unverified", 1)
    internal val JSON_ONLY = PromptRef("json-only", 1)

    fun text(ref: PromptRef): String {
        val stream = requireNotNull(Prompts::class.java.getResourceAsStream("/prompts/$ref.txt")) { "no prompt $ref" }
        return stream.bufferedReader().use { it.readText().trim() }
    }
}
