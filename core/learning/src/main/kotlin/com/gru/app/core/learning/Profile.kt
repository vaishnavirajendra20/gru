package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.StudyConcept

private const val LATELY = 3
private const val TROUBLE = 2
private const val HALF = 0.5f

/** A share of an answer at or above this counts as right. */
const val RIGHT = 0.8f

/** What has been seen about one topic. The counts are observed; [seemsHard] is inferred from them. */
data class Topic(
    val concept: StudyConcept,
    val evidence: List<Evidence>,
    val mastery: Mastery,
) {
    val read = evidence.count { it.source == EvidenceSource.READ }
    val asked = evidence.count { it.source == EvidenceSource.ASKED }
    private val answers = evidence.filter { it.share != null }.sortedBy { it.at }
    val answered = answers.size
    val right = answers.count { it.share!! >= RIGHT }
    val rightAlone = answers.count { it.share!! >= RIGHT && !it.helped }
    val lastSeen = evidence.maxOfOrNull { it.at } ?: 0

    /** Two of the last three answers were less than half right. */
    val seemsHard = answers.takeLast(LATELY).count { it.share!! < HALF } >= TROUBLE
}

object Profile {
    /** Every topic with something seen about it, the most recent first. Nothing is claimed without evidence. */
    fun topics(
        concepts: List<StudyConcept>,
        evidence: List<Evidence>,
        now: Long,
    ): List<Topic> {
        val by = evidence.filterNot { it.removed }.groupBy { it.conceptId }
        return concepts
            .mapNotNull { concept ->
                by[concept.id]?.let { Topic(concept, it, mastery(it, now)) }
            }.sortedByDescending { it.lastSeen }
    }
}
