package com.gru.app.core.learning

import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.model.StudyConcept
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestPaper

/** The highest help level of the tutor, at which the worked solution was shown. */
private const val SHOWN = 6

/**
 * Turns what the student did into evidence (T10.3.1 and T10.3.3). Seeing something only says it was seen; only an
 * answer says how well it was known.
 */
object Collector {
    /** What stands on the pages reached in a file. */
    fun read(
        sources: List<ConceptSource>,
        documentId: String,
        reached: Int,
        at: Long,
    ): List<Evidence> =
        sources
            .filter { it.documentId == documentId && it.page <= reached }
            .map { it.conceptId }
            .distinct()
            .map { Evidence(it, EvidenceSource.READ, documentId, at, documentId) }

    /** A question the student asked in a file's chat. */
    fun asked(
        concepts: List<StudyConcept>,
        messageId: String,
        text: String,
        documentId: String?,
        at: Long,
    ): List<Evidence> = mentioned(text, concepts).map { Evidence(it.id, EvidenceSource.ASKED, messageId, at, documentId) }

    /** A problem worked with the tutor. One whose solution was shown says nothing about what the student can do. */
    fun tutor(
        concepts: List<StudyConcept>,
        attempt: StudentAttempt,
    ): List<Evidence> {
        val solved = attempt.finished && attempt.level < SHOWN
        val share =
            when {
                solved -> 1f
                !attempt.finished && attempt.failed > 0 -> 0f
                else -> null
            }
        val id = "${attempt.documentId}:${attempt.problem.hashCode()}:${share ?: "seen"}"
        return mentioned(attempt.problem, concepts).map {
            val documentId = attempt.documentId.ifEmpty { null }
            Evidence(it.id, EvidenceSource.TUTOR, id, attempt.updatedAt, documentId, helped = attempt.level > 0, share = share)
        }
    }

    /** Marked answers. Marking that was unsure, and answers left blank, are not used as mistakes. */
    fun test(
        concepts: List<StudyConcept>,
        test: TestPaper,
        attempt: TestAttempt,
    ): List<Evidence> {
        val at = attempt.submittedAt ?: return emptyList()
        return attempt.evaluations.filter { it.outOf > 0 && !it.needsReview }.flatMap { evaluation ->
            val question = test.questions.firstOrNull { it.id == evaluation.questionId } ?: return@flatMap emptyList()
            val about = "${question.text} ${question.answerKey} ${question.sources.firstOrNull()?.quote.orEmpty()}"
            val helped = attempt.answers.any { it.questionId == question.id && (it.helpUsed || it.revealed) }
            val mistakes =
                evaluation.mistakes
                    .map { it.kind }
                    .filter { it != MistakeKind.NOT_ANSWERED }
                    .toSet()
            mentioned(about, concepts).map {
                Evidence(
                    it.id,
                    EvidenceSource.TEST,
                    "${attempt.id}:${question.id}",
                    at,
                    questionType = question.type,
                    level = question.difficulty.level,
                    helped = helped,
                    share = evaluation.marks.toFloat() / evaluation.outOf,
                    confidence = evaluation.confidence,
                    mistakes = mistakes,
                )
            }
        }
    }
}
