package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestSource

const val MOST_QUESTIONS = 30
const val LONGEST_MINUTES = 240

/** What is wrong with a request, so that the screen can say it (T7.1.1 accept: a valid generation request). */
enum class RequestProblem { NO_SOURCE, BAD_PAGES, BAD_COUNT, NO_TYPE, LEVELS_REVERSED, BAD_TIME, LANGUAGE, NO_PAPER }

fun TestConfig.problems(): List<RequestProblem> =
    buildList {
        if (mode == TestMode.PAST_PAPER) {
            // The paper gives the questions, so sources, count and types are not asked for.
            if (paperId == null) add(RequestProblem.NO_PAPER)
        } else {
            if (sources.isEmpty()) add(RequestProblem.NO_SOURCE)
            if (questionCount !in 1..MOST_QUESTIONS) add(RequestProblem.BAD_COUNT)
            if (types.isEmpty()) add(RequestProblem.NO_TYPE)
        }
        if (sources.any(::badPages)) add(RequestProblem.BAD_PAGES)
        if (from > to) add(RequestProblem.LEVELS_REVERSED)
        if (minutes != null && minutes !in 1..LONGEST_MINUTES) add(RequestProblem.BAD_TIME)
        if (language != "en") add(RequestProblem.LANGUAGE)
    }

private fun badPages(source: TestSource): Boolean {
    val first = source.first ?: 1
    return first < 1 || (source.last ?: first) < first
}

/** Ready-made choices; the student picks the files and may change anything. */
@Suppress("MagicNumber") // the numbers are the presets themselves
enum class Preset(
    val count: Int,
    val types: Set<QuestionType>,
    val mode: TestMode,
    val from: Level,
    val to: Level,
    val minutes: Int?,
) {
    QUICK_QUIZ(5, setOf(QuestionType.MCQ, QuestionType.TRUE_FALSE), TestMode.PRACTICE, Level.RECALL, Level.UNDERSTANDING, null),
    CHAPTER_TEST(
        10,
        setOf(QuestionType.MCQ, QuestionType.DEFINITION, QuestionType.SHORT, QuestionType.PROBLEM),
        TestMode.PRACTICE,
        Level.RECALL,
        Level.ANALYSIS,
        null,
    ),
    EXAM_PRACTICE(
        10,
        setOf(QuestionType.SHORT, QuestionType.LONG, QuestionType.PROBLEM, QuestionType.SCENARIO),
        TestMode.EXAM,
        Level.UNDERSTANDING,
        Level.TRANSFER,
        30,
    ),
    ;

    fun config(sources: List<TestSource>) = TestConfig(sources, count, types, mode, from, to, minutes)
}
