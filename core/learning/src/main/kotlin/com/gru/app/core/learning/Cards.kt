package com.gru.app.core.learning

import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.RevisionKind
import com.gru.app.core.model.RevisionStatus
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestPaper

private const val MINUTES_PER_ITEM = 2
private const val HALF = 0.5f

object Cards {
    /**
     * A card for each topic the student has worked on that a file defines: its name in front, the file's sentence
     * behind (T10.6.3). A topic only come across gets none.
     */
    fun fromConcepts(
        topics: List<Topic>,
        sources: List<ConceptSource>,
        now: Long,
    ): List<RevisionItem> {
        val definitions = sources.filter { it.defines }.groupBy { it.conceptId }
        return topics.filter { it.mastery.state > MasteryState.ENCOUNTERED }.mapNotNull { topic ->
            val all = definitions[topic.concept.id] ?: return@mapNotNull null
            val source = all.firstOrNull { it.documentId == topic.concept.preferredDocumentId } ?: all.first()
            RevisionItem(
                "concept:${topic.concept.id}",
                topic.concept.id,
                RevisionKind.CONCEPT,
                topic.concept.name,
                source.quote,
                source.documentId,
                now,
            )
        }
    }

    /** A card for each marked answer that was mostly wrong: the question, and the key it was marked against. */
    fun fromMistakes(
        topics: List<Topic>,
        test: TestPaper,
        attempt: TestAttempt,
        now: Long,
    ): List<RevisionItem> =
        attempt.evaluations
            .filter { it.outOf > 0 && !it.needsReview && it.marks < it.outOf * HALF }
            .mapNotNull { evaluation ->
                val question = test.questions.firstOrNull { it.id == evaluation.questionId } ?: return@mapNotNull null
                val about = mentioned("${question.text} ${question.answerKey}", topics.map { it.concept }, 1)
                val options = question.options.joinToString("") { "\n• $it" }
                RevisionItem(
                    "card:${test.id}:${question.id}",
                    about.firstOrNull()?.id.orEmpty(),
                    RevisionKind.CARD,
                    question.text + options,
                    question.answerKey,
                    due = now,
                )
            }

    /**
     * What to go through in the time there is: due items only, those for the most recommended topics first
     * (T10.6.1). About two minutes each.
     */
    fun session(
        items: List<RevisionItem>,
        recommendations: List<Recommendation>,
        now: Long,
        minutes: Int,
    ): List<RevisionItem> {
        val rank = recommendations.withIndex().associate { (index, it) -> it.topic.concept.id to index }
        return items
            .filter { it.status == RevisionStatus.ACTIVE && it.due <= now }
            .sortedWith(compareBy<RevisionItem> { rank[it.conceptId] ?: Int.MAX_VALUE }.thenBy { it.due }.thenBy { it.id })
            .take(minutes / MINUTES_PER_ITEM)
    }
}

/** How many items a day get through everything active once before an exam [days] away (T10.6.3). */
fun perDay(
    active: Int,
    days: Int,
): Int = if (days <= 0) active else (active + days - 1) / days
