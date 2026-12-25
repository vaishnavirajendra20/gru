package com.gru.app.core.assessment

import com.gru.app.core.model.Evaluation
import com.gru.app.core.model.Mistake
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.PointResult
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.verification.Fit

/** Whether an answer makes one point, with the words of the answer that make it. */
data class Judgement(
    val met: Boolean,
    val quote: String,
)

/** The semantic check (T7.8.2). Null when it cannot say. */
fun interface PointJudge {
    suspend fun judge(
        question: String,
        point: String,
        answer: String,
    ): Judgement?
}

/** This much of a point's words, the right way round, is taken as saying it. */
private const val SAID = 0.75

/** With the judge's yes, this much is enough to be checked against. */
private const val SUPPORTED = 0.35
private const val SURE = 1f
private const val LIKELY = 0.8f
private const val DOUBTFUL = 0.5f
private const val GUESS = 0.3f
private const val NEEDS_REVIEW = 0.6f

/** What was found for one point. */
internal data class Found(
    val point: RubricPoint,
    val awarded: Boolean,
    val evidence: String,
    val confidence: Float,
    val mistake: Mistake? = null,
)

/**
 * Marks one answer against its rubric. Picked options and numbers are marked by rule. A point in words is given when
 * the answer says it the right way round; when only the model says so, and nothing in the words bears it out, the
 * answer never gets full marks and the student is asked to check (T7.8.3).
 */
class Grader(
    private val judge: PointJudge? = null,
) {
    suspend fun grade(
        question: Question,
        answer: TestAnswer,
    ): Evaluation {
        if (answer.blank) return blank(question)
        return when (question.type) {
            QuestionType.MCQ -> picked(question, answer)
            QuestionType.TRUE_FALSE -> judged(question, answer)
            else -> evaluation(question, question.rubric.points.map { found(question, it, answer.text) }, answer.text)
        }
    }

    private fun picked(
        question: Question,
        answer: TestAnswer,
    ): Evaluation {
        // A paper's question without a scheme has no key.
        if (question.correct == null) return unmarked(question)
        val right = answer.choice == question.correct
        val chosen = answer.choice?.let { question.options.getOrNull(it) }.orEmpty()
        val why = answer.choice?.let { question.rationales.getOrNull(it) }.orEmpty()
        val point = question.rubric.points.first()
        val mistake = Mistake(MistakeKind.WRONG_CLAIM, why.ifEmpty { "That is not the right option." }, chosen)
        return made(question, listOf(Found(point, right, chosen, SURE, mistake.takeUnless { right })), emptyList())
    }

    private suspend fun judged(
        question: Question,
        answer: TestAnswer,
    ): Evaluation {
        val choice = question.rubric.points.first()
        val right = answer.choice == question.correct
        val said = answer.choice?.let { question.options.getOrNull(it) }.orEmpty()
        val wrong = Mistake(MistakeKind.WRONG_CLAIM, "The statement is ${choice.text.lowercase()}.", said)
        val first = Found(choice, right, said, SURE, wrong.takeUnless { right })
        val reasons =
            question.rubric.points.drop(1).map {
                if (right && answer.text.isNotBlank()) {
                    found(question, it, answer.text)
                } else {
                    Found(it, false, "", SURE, Mistake(MistakeKind.MISSING, "Say why: ${it.text}"))
                }
            }
        return made(question, listOf(first) + reasons, emptyList())
    }

    private suspend fun found(
        question: Question,
        point: RubricPoint,
        answer: String,
    ): Found =
        when {
            isValue(point.text) -> value(point, answer)
            isRelation(point.text) -> relation(point, answer)
            else -> words(question.text, point, answer)
        }

    private fun value(
        point: RubricPoint,
        answer: String,
    ): Found {
        val fit = valueFit(answer, point.text)
        if (fit == Fit.CORRECT) return Found(point, true, answer.substringAfterLast('=').trim(), SURE)
        val kind = if (fit == Fit.UNIT_MISSING || fit == Fit.WRONG_KIND_OF_UNIT) MistakeKind.UNITS else MistakeKind.CALCULATION
        val note = if (kind == MistakeKind.UNITS) "Check the unit: the answer is ${point.text}." else "The value should be ${point.text}."
        return Found(point, false, "", SURE, Mistake(kind, note, answer.substringAfterLast('=').trim()))
    }

    private fun relation(
        point: RubricPoint,
        answer: String,
    ): Found =
        if (methodShown(answer, point.text)) {
            Found(point, true, answer.lineSequence().first().trim(), LIKELY)
        } else {
            Found(point, false, "", LIKELY, Mistake(MistakeKind.REASONING, "Show the relation used: ${point.text}."))
        }

    private suspend fun words(
        question: String,
        point: RubricPoint,
        answer: String,
    ): Found {
        val match = match(point.text, answer)
        val missing = Mistake(MistakeKind.MISSING, "Missing: ${point.text}")
        if (match.opposite && match.share >= SUPPORTED) {
            val note = "This says the opposite of: ${point.text}"
            return Found(point, false, "", LIKELY, Mistake(MistakeKind.CONTRADICTION, note, match.sentence))
        }
        if (keywordsOnly(answer)) return Found(point, false, "", DOUBTFUL, missing)
        if (match.share >= SAID && !match.turnLost) return Found(point, true, match.sentence, LIKELY)
        val opinion = judge?.judge(question, point.text, answer)
        // A quote the answer does not contain is no evidence.
        val quoted = opinion?.met == true && opinion.quote.isNotBlank() && answer.contains(opinion.quote.trim(), ignoreCase = true)
        return when {
            quoted && match.share >= SUPPORTED && !match.turnLost -> Found(point, true, opinion.quote.trim(), DOUBTFUL)
            quoted -> Found(point, true, opinion.quote.trim(), GUESS)
            else -> Found(point, false, "", if (match.share < SUPPORTED) LIKELY else DOUBTFUL, missing)
        }
    }

    private fun evaluation(
        question: Question,
        found: List<Found>,
        answer: String,
    ): Evaluation {
        if (question.rubric.marks == 0) return unmarked(question)
        // A statement the rubric lists as wrong, said by the answer the same way round.
        val wrong =
            question.rubric.commonErrors.mapNotNull { error ->
                val match = match(error, answer)
                Mistake(MistakeKind.WRONG_CLAIM, "This is not right: $error", match.sentence)
                    .takeIf { match.share >= SAID && !match.opposite && !keywordsOnly(answer) }
            }
        return made(question, found, wrong)
    }

    private fun made(
        question: Question,
        found: List<Found>,
        wrong: List<Mistake>,
    ): Evaluation {
        val outOf = question.rubric.marks
        val earned = found.filter { it.awarded }.sumOf { it.point.marks }
        val unverified = found.any { it.awarded && it.confidence <= GUESS }
        // Never full marks beside a wrong statement, or on a claim nothing but the model bears out.
        val marks = if ((unverified || wrong.isNotEmpty()) && earned >= outOf) (outOf - 1).coerceAtLeast(0) else earned
        val confidence = found.minOfOrNull { it.confidence } ?: SURE
        val points = found.map { PointResult(it.point.text, if (it.awarded) it.point.marks else 0, it.point.marks, it.evidence) }
        val mistakes = found.mapNotNull { it.mistake } + wrong
        val review = confidence < NEEDS_REVIEW
        val feedback = feedback(question, points, mistakes, review)
        return Evaluation(question.id, marks, outOf, points, mistakes, confidence, review, feedback)
    }

    private fun blank(question: Question): Evaluation {
        val points = question.rubric.points.map { PointResult(it.text, 0, it.marks) }
        val mistakes = listOf(Mistake(MistakeKind.NOT_ANSWERED, "Not answered."))
        val feedback = feedback(question, points, mistakes, false)
        return Evaluation(question.id, 0, question.rubric.marks, points, mistakes, SURE, false, feedback)
    }

    private fun unmarked(question: Question) =
        Evaluation(question.id, 0, 0, emptyList(), emptyList(), 0f, true, "No mark scheme covers this question, so it is not marked.")
}
