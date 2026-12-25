package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode

/** The levels a kind of question can reach. */
val QuestionType.levels: ClosedRange<Level>
    get() =
        when (this) {
            QuestionType.MCQ -> Level.RECALL..Level.APPLICATION
            QuestionType.DEFINITION, QuestionType.LABELLING -> Level.RECALL..Level.RECALL
            QuestionType.TRUE_FALSE, QuestionType.SHORT -> Level.UNDERSTANDING..Level.UNDERSTANDING
            QuestionType.PROBLEM -> Level.APPLICATION..Level.APPLICATION
            QuestionType.LONG, QuestionType.COMPARE -> Level.ANALYSIS..Level.ANALYSIS
            QuestionType.SCENARIO -> Level.EVALUATION..Level.TRANSFER
        }

fun QuestionType.reaches(
    from: Level,
    to: Level,
) = levels.start <= to && levels.endInclusive >= from

/** The terms a question uses that are defined elsewhere in the selection: what must be known first (T7.6.1). */
fun Question.withPrerequisites(definitions: List<Definition>): Question {
    val here = sources.joinToString(" ") { it.quote }.lowercase()
    val asked = "$text $answerKey".lowercase()
    val needed =
        definitions
            .map { it.term }
            .distinct()
            .filter { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(asked) && "$it " !in here }
    return copy(difficulty = difficulty.copy(prerequisites = needed))
}

/**
 * Easiest first, so that a student warms up; in learning mode the kinds are mixed instead, which helps them be told
 * apart (T7.6.2).
 */
fun ordered(
    questions: List<Question>,
    mode: TestMode,
): List<Question> {
    val easyFirst = questions.sortedWith(compareBy({ it.difficulty.level }, { it.difficulty.steps }))
    if (mode != TestMode.LEARN) return easyFirst
    val queues = easyFirst.groupBy { it.type }.values.map { it.toMutableList() }
    return buildList {
        while (size < questions.size) queues.forEach { queue -> queue.removeFirstOrNull()?.let(::add) }
    }
}

private const val DOING_WELL = 0.8
private const val STRUGGLING = 0.4
private const val RECENT = 2

/**
 * The range to ask next, from the shares of marks got in the latest attempts, oldest first: up one level after two
 * good ones, down one after two poor ones, otherwise the same.
 */
fun TestConfig.adjusted(scores: List<Double>): TestConfig {
    val recent = scores.takeLast(RECENT)
    if (recent.size < RECENT) return this
    val step =
        when {
            recent.all { it >= DOING_WELL } -> 1
            recent.all { it <= STRUGGLING } -> -1
            else -> 0
        }

    fun moved(level: Level) = Level.entries[(level.ordinal + step).coerceIn(0, Level.entries.lastIndex)]
    return copy(from = moved(from), to = moved(to))
}
