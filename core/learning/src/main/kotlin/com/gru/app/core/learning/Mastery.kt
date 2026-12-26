package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.Level

private const val DAY = 86_400_000L
private const val PARTLY = 0.5f

/** How well a topic is known (T10.3.2), lowest first. [NEEDS_REVISION] stands for a topic once shown and now doubtful. */
enum class MasteryState {
    NOT_ENCOUNTERED,
    ENCOUNTERED,
    STUDIED,
    PRACTISED_WITH_HELP,
    DEMONSTRATED,
    DEMONSTRATED_NEW_CONTEXT,
    NEEDS_REVISION,
}

/** The numbers in the rules, together so that how much each matters can be tried (T10.3.4). */
data class MasteryRules(
    /** A share of an answer at or above this is a right answer. */
    val right: Float = RIGHT,
    /** Marking less sure than this never raises a state. */
    val sure: Float = 0.6f,
    /** A right answer picked from choices can be a guess; this many count as one answer in the student's own words. */
    val picks: Int = 2,
    val staleDays: Int = 30,
    val staleDaysNewContext: Int = 60,
)

/** A state and what it rests on, for the student to check. */
data class Mastery(
    val state: MasteryState,
    /** Right answers given without help. */
    val alone: Int = 0,
    /** Set for [MasteryState.NEEDS_REVISION]: true after a wrong answer, false after a long gap. */
    val slipped: Boolean = false,
    val lastAlone: Long? = null,
)

/**
 * The state of one topic from its evidence, by rules anyone can follow. Reading and being told never go above
 * [MasteryState.STUDIED]; only the student's own unhelped answers go above practice with help.
 */
fun mastery(
    evidence: List<Evidence>,
    now: Long,
    rules: MasteryRules = MasteryRules(),
): Mastery {
    val seen = evidence.filterNot { it.removed }.sortedBy { it.at }
    if (seen.isEmpty()) return Mastery(MasteryState.NOT_ENCOUNTERED)
    val answers = seen.filter { it.share != null }
    // A card the student marked themselves is practice, not a checked answer.
    val checked = answers.filter { it.source != EvidenceSource.CARD && it.confidence >= rules.sure }
    val alone = checked.filter { it.share!! >= rules.right && !it.helped }
    val produced = alone.filterNot { it.questionType?.chosen == true }
    val demonstrated = produced.isNotEmpty() || alone.size >= rules.picks
    if (!demonstrated) return Mastery(undemonstrated(seen, answers), alone.size)
    val last = alone.last().at
    val newContext =
        alone.map { it.questionType to it.source }.distinct().size > 1 &&
            alone.any { (it.level ?: Level.RECALL) >= Level.APPLICATION }
    val days = if (newContext) rules.staleDaysNewContext else rules.staleDays
    val slipped = checked.any { it.at > last && it.share!! < PARTLY }
    val state =
        when {
            slipped || now - last > days * DAY -> MasteryState.NEEDS_REVISION
            newContext -> MasteryState.DEMONSTRATED_NEW_CONTEXT
            else -> MasteryState.DEMONSTRATED
        }
    return Mastery(state, alone.size, slipped, last)
}

private fun undemonstrated(
    seen: List<Evidence>,
    answers: List<Evidence>,
) = when {
    answers.any { it.share!! >= PARTLY } -> MasteryState.PRACTISED_WITH_HELP
    seen.all { it.source == EvidenceSource.READ } -> MasteryState.ENCOUNTERED
    else -> MasteryState.STUDIED
}
