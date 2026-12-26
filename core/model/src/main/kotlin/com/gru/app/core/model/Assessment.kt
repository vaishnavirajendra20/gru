package com.gru.app.core.model

/** The kinds of question a test can hold (master plan 8.1). */
enum class QuestionType {
    MCQ,
    TRUE_FALSE,
    DEFINITION,
    SHORT,
    LONG,
    COMPARE,
    PROBLEM,
    LABELLING,
    SCENARIO,
    ;

    /** Answered by picking one of the options; marked by rule, with no judgement. */
    val chosen get() = this == MCQ || this == TRUE_FALSE
}

enum class TestMode { LEARN, PRACTICE, EXAM, PAST_PAPER }

/** The six levels of master plan 8.2. */
enum class Level { RECALL, UNDERSTANDING, APPLICATION, ANALYSIS, EVALUATION, TRANSFER }

/** Not one score: the level, what must be known first, and how many steps of reasoning it takes (T7.6.1). */
data class Difficulty(
    val level: Level,
    val steps: Int = 1,
    val prerequisites: List<String> = emptyList(),
)

/** One chosen file, or the pages [first] to [last] of it. */
data class TestSource(
    val documentId: String,
    val first: Int? = null,
    val last: Int? = null,
)

/** What the student asked for (T7.1.1). */
data class TestConfig(
    val sources: List<TestSource>,
    val questionCount: Int,
    val types: Set<QuestionType>,
    val mode: TestMode = TestMode.PRACTICE,
    val from: Level = Level.RECALL,
    val to: Level = Level.APPLICATION,
    val minutes: Int? = null,
    val language: String = "en",
    /** Past-paper mode: the paper, and its mark scheme when there is one (T7.1.4). */
    val paperId: String? = null,
    val schemeId: String? = null,
    /** Topics the questions should lean towards; empty spreads them evenly (T10.7). */
    val focus: List<String> = emptyList(),
)

/** The words of the student's file that a question rests on. */
data class QuestionSource(
    val documentId: String,
    val title: String,
    val page: Int,
    val quote: String,
)

data class RubricPoint(
    val text: String,
    val marks: Int = 1,
    val required: Boolean = true,
)

/** How an answer earns marks. [commonErrors] are statements that should be pointed out when an answer makes them. */
data class Rubric(
    val points: List<RubricPoint>,
    val commonErrors: List<String> = emptyList(),
) {
    val marks get() = points.sumOf { it.marks }
}

/** One question with its hidden key (master plan 8.3). */
data class Question(
    val id: String,
    val type: QuestionType,
    val text: String,
    val rubric: Rubric,
    val answerKey: String,
    val sources: List<QuestionSource>,
    val difficulty: Difficulty,
    val objective: String = "",
    val options: List<String> = emptyList(),
    val correct: Int? = null,
    /** Why each option is right or wrong, in the order of [options]. */
    val rationales: List<String> = emptyList(),
    val concepts: List<String> = emptyList(),
    val alternatives: List<String> = emptyList(),
    val misconceptions: List<String> = emptyList(),
    /** Goes beyond the selected content; the student is told so (T7.5.1). */
    val extension: Boolean = false,
)

data class TestPaper(
    val id: String,
    val title: String,
    val config: TestConfig,
    val questions: List<Question>,
    val createdAt: Long,
) {
    val marks get() = questions.sumOf { it.rubric.marks }
}

/** A typed answer, or the option picked, with how it was arrived at (T7.7). */
data class TestAnswer(
    val questionId: String,
    val text: String = "",
    val choice: Int? = null,
    val millis: Long = 0,
    val helpUsed: Boolean = false,
    /** The key was looked at before submitting. */
    val revealed: Boolean = false,
) {
    val blank get() = text.isBlank() && choice == null
}

/** Things noticed during an exam-practice attempt. None of them proves anything on its own (T7.7.4). */
enum class IntegrityEvent { LEFT_APP, SPLIT_SCREEN, LARGE_PASTE, HELP_ASKED, KEY_REVEALED }

data class IntegrityFlag(
    val event: IntegrityEvent,
    val at: Long,
)

data class TestAttempt(
    val id: String,
    val testId: String,
    val startedAt: Long,
    val submittedAt: Long? = null,
    val answers: List<TestAnswer> = emptyList(),
    val flags: List<IntegrityFlag> = emptyList(),
    val evaluations: List<Evaluation> = emptyList(),
) {
    val marks get() = evaluations.sumOf { it.marks }
    val outOf get() = evaluations.sumOf { it.outOf }
}

/** One rubric point against one answer; [evidence] is the student's own words, empty when nothing matched. */
data class PointResult(
    val point: String,
    val marks: Int,
    val outOf: Int,
    val evidence: String = "",
)

/** Why a mark was lost, for the Testbook and the learning record (T7.9.1). */
enum class MistakeKind { MISSING, WRONG_CLAIM, CONTRADICTION, CALCULATION, UNITS, REASONING, TERMINOLOGY, NOT_ANSWERED }

data class Mistake(
    val kind: MistakeKind,
    val note: String,
    /** The student's words it rests on, when there are any. */
    val evidence: String = "",
)

/** The marking of one answer (T7.8.1). */
data class Evaluation(
    val questionId: String,
    val marks: Int,
    val outOf: Int,
    val points: List<PointResult>,
    val mistakes: List<Mistake>,
    /** How sure the marking is, from 0 to 1. */
    val confidence: Float,
    /** Not sure enough to stand on its own; the student is asked to check it (T7.8.3). */
    val needsReview: Boolean,
    val feedback: String,
)
