package com.gru.app.core.teaching

import com.gru.app.core.model.Depth

private const val FULL_SOLUTION = 6
private const val EXAM_MOST_HELP = 2

/** What is known about the student for the request in hand. */
data class Signals(
    /** The hint level already given on this problem; 0 before any. */
    val hintLevel: Int = 0,
    /** Tries since the last hint that did not get further. */
    val failedAttempts: Int = 0,
    val attempted: Boolean = false,
    /** Chosen by the student, or worked out from what they have done. */
    val level: Depth? = null,
    /** The student pressed for the whole solution. */
    val outright: Boolean = false,
    /** The same kind of mistake has been recorded more than once (from memory, Part 5.9). */
    val repeatedError: Boolean = false,
    /** The student picked [level] on screen, so nothing remembered changes it. */
    val levelChosen: Boolean = false,
)

/** How one request is to be taught (plan section 8.4). [reason] is shown to the student who asks why. */
data class PolicyDecision(
    val taskType: TaskType,
    val learningObjective: String,
    val estimatedLevel: Depth,
    val prerequisites: List<String> = emptyList(),
    val misconceptions: List<String> = emptyList(),
    val strategyId: String,
    /** 0 when there is no solution to lead up to; 6 is the full worked solution. */
    val hintLevel: Int,
    val responseDepth: Depth,
    val askFollowUp: Boolean,
    val showWorkedExample: Boolean,
    val generateVisual: Boolean = false,
    val createPracticeQuestion: Boolean,
    val sourceEvidenceIds: List<String> = emptyList(),
    val confidence: Float,
    val reason: String,
    /** Added to what the model is asked. */
    val guidance: String,
) {
    /** True when the whole answer may be given now. */
    val mayReveal get() = hintLevel == 0 || hintLevel == FULL_SOLUTION

    init {
        require(hintLevel in 0..FULL_SOLUTION) { "bad hint level" }
        require(confidence in 0f..1f) { "bad confidence" }
        require(reason.isNotBlank()) { "a decision has a reason" }
    }
}

/**
 * Decides how to teach by fixed rules (plan T5.2.2), in this order: an explicit request of the student, the mode, the
 * kind of task, the level. The model writes the words and decides none of this.
 */
object PolicyEngine {
    private val ASKED_OUTRIGHT =
        Regex(
            """\b(just (explain|tell me|give me|show me|answer)|give me the (full )?(answer|solution)""" +
                """|show (me )?the (full |whole )?(answer|solution|working)|i give up on this (one|question))\b""",
            RegexOption.IGNORE_CASE,
        )

    fun askedOutright(text: String?) = text != null && ASKED_OUTRIGHT.containsMatchIn(text)

    fun decide(
        task: TaskType,
        mode: TeachingMode,
        question: String?,
        signals: Signals = Signals(),
    ): PolicyDecision {
        val rules = TeachingLibrary.rules(mode)
        val outright = signals.outright || askedOutright(question)
        val hint = hintLevel(task, mode, rules, outright, signals)
        val level = signals.level ?: Depth.INTERMEDIATE
        val guidance = listOf(rules.guidance, wording(level)).filter(String::isNotEmpty).joinToString(" ")
        val strategy = StrategyLibrary.select(situation(task, mode, hint, signals) + subjectSituation(question, hint))
        return PolicyDecision(
            taskType = task,
            learningObjective = objective(task),
            estimatedLevel = level,
            strategyId = strategy.ref,
            hintLevel = hint,
            responseDepth = level,
            askFollowUp = rules.checkAfter && !outright,
            showWorkedExample = hint == FULL_SOLUTION,
            createPracticeQuestion = hint == FULL_SOLUTION && mode != TeachingMode.QUICK_ANSWER,
            confidence = if (task == TaskType.CONCEPT) CONCEPT_CONFIDENCE else RULE_CONFIDENCE,
            reason = reason(mode, outright, hint),
            guidance = guidance,
        )
    }

    private fun hintLevel(
        task: TaskType,
        mode: TeachingMode,
        rules: ModeRules,
        outright: Boolean,
        signals: Signals,
    ): Int {
        if (!task.solvable) return 0
        val next = maxOf(1, signals.hintLevel + if (signals.failedAttempts > 0) 1 else 0)
        return when {
            outright || !rules.hintFirst || next >= rules.revealAtLevel -> FULL_SOLUTION
            mode == TeachingMode.EXAM_PRACTICE -> minOf(next, EXAM_MOST_HELP)
            else -> minOf(next, FULL_SOLUTION)
        }
    }

    private fun situation(
        task: TaskType,
        mode: TeachingMode,
        hint: Int,
        signals: Signals,
    ): Set<String> =
        buildSet {
            when (hint) {
                in 1..LAST_HINT -> add("hint-early")
                PARTIAL -> add("hint-partial")
                GUIDED -> add("hint-guided")
                FULL_SOLUTION -> add("hint-full")
            }
            if (signals.repeatedError) add("repeated-error")
            if (mode == TeachingMode.QUICK_ANSWER) add("quick-answer-mode")
            add("${task.name.lowercase().replace('_', '-')}-task")
        }

    /** Physics and chemistry begin a problem their own way. */
    private fun subjectSituation(
        question: String?,
        hint: Int,
    ): Set<String> {
        val subject = question?.let(Subject::of) ?: return emptySet()
        val early = hint in 1..LAST_HINT && subject != Subject.MATHS
        return if (early) setOf("${subject.name.lowercase()}-hint-early") else emptySet()
    }

    /** Nothing is added for the middle level, so the usual answer is as before. */
    private fun wording(level: Depth) =
        when (level) {
            Depth.BEGINNER -> "Use short sentences and everyday words."
            Depth.INTERMEDIATE -> ""
            Depth.ADVANCED -> "Include the conditions and assumptions."
            Depth.EXAM -> "Use the exact terms an examiner expects."
            Depth.REVISION -> "Give only the key points."
        }

    private fun objective(task: TaskType) =
        when (task) {
            TaskType.FACTUAL -> "Know the fact and where it is stated"
            TaskType.CONCEPT -> "Understand the idea well enough to restate it"
            TaskType.PROBLEM_SOLVING -> "Solve this kind of problem"
            TaskType.PROCEDURE -> "Carry out the steps in order"
            TaskType.MISCONCEPTION -> "Find and correct the mistaken idea"
            TaskType.EXAM_HELP -> "Answer as an exam expects"
            TaskType.REVISION -> "Recall it without looking"
            TaskType.META_LEARNING -> "Choose a way of studying"
        }

    private fun reason(
        mode: TeachingMode,
        outright: Boolean,
        hint: Int,
    ): String {
        val name = mode.id.replace('-', ' ')
        return when {
            outright -> "You asked for it outright, so it is given in full."
            hint in 1 until FULL_SOLUTION -> "In $name mode a problem starts with hints. This is hint level $hint of 6."
            hint == FULL_SOLUTION -> "In $name mode the full solution is given now."
            else -> "In $name mode this is explained directly from your files."
        }
    }

    private const val LAST_HINT = 3
    private const val PARTIAL = 4
    private const val GUIDED = 5
    private const val CONCEPT_CONFIDENCE = 0.6f
    private const val RULE_CONFIDENCE = 0.8f
}
