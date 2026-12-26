package com.gru.app.core.learning

import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestSource

private const val TOPICS = 3
private const val QUESTIONS = 5
private const val REST = 12 * 3_600_000L

/** A practice test chosen from the record, with the topics it leans towards and why, for the student to see. */
data class PracticePlan(
    val config: TestConfig,
    val topics: List<Recommendation>,
)

object Practice {
    /**
     * The most recommended topics that a file says something about, those just practised resting for half a day unless
     * there is nothing else. The levels follow how far the first of them has got. Null when there is nothing to ask.
     */
    fun plan(
        recommendations: List<Recommendation>,
        sources: List<ConceptSource>,
        now: Long,
    ): PracticePlan? {
        val files = sources.groupBy { it.conceptId }
        val usable = recommendations.filter { it.topic.concept.id in files }
        val rested = usable.filterNot { it.topic.answered > 0 && now - it.topic.lastSeen < REST }
        val chosen = rested.ifEmpty { usable }.take(TOPICS)
        val first = chosen.firstOrNull() ?: return null
        val (from, to) = levels(first.topic.mastery.state)
        val documents =
            chosen
                .map { recommendation ->
                    val concept = recommendation.topic.concept
                    val all = files.getValue(concept.id)
                    (all.firstOrNull { it.documentId == concept.preferredDocumentId } ?: all.first()).documentId
                }.distinct()
        val config =
            TestConfig(
                documents.map { TestSource(it) },
                QUESTIONS,
                QuestionType.entries.filter { it != QuestionType.LABELLING }.toSet(),
                from = from,
                to = to,
                focus = chosen.map { it.topic.concept.name },
            )
        return PracticePlan(config, chosen)
    }

    /** Harder only once the easier has been shown. */
    private fun levels(state: MasteryState): Pair<Level, Level> =
        when (state) {
            MasteryState.NOT_ENCOUNTERED, MasteryState.ENCOUNTERED, MasteryState.STUDIED -> {
                Level.RECALL to Level.UNDERSTANDING
            }

            MasteryState.PRACTISED_WITH_HELP -> {
                Level.RECALL to Level.APPLICATION
            }

            MasteryState.DEMONSTRATED, MasteryState.NEEDS_REVISION -> {
                Level.UNDERSTANDING to Level.APPLICATION
            }

            MasteryState.DEMONSTRATED_NEW_CONTEXT -> {
                Level.APPLICATION to Level.ANALYSIS
            }
        }
}
