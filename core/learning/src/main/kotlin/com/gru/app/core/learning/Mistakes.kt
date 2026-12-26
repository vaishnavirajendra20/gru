package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.StudyConcept

private const val REPEATED = 2

enum class MistakeStatus {
    /** Not yet followed by a right answer without help. */
    OPEN,

    /** A right answer without help came after it. */
    CORRECTED,

    /** It came back after being corrected. */
    BACK,
}

/** One kind of mistake about one topic, over time (T10.4.1). */
data class MistakeHistory(
    val concept: StudyConcept,
    val kind: MistakeKind,
    val times: Int,
    val corrections: Int,
    val status: MistakeStatus,
    val lastAt: Long,
) {
    /** Worth the student's attention: made more than once and not since put right, or back again. */
    val recurring get() = status == MistakeStatus.BACK || (status == MistakeStatus.OPEN && times >= REPEATED)
}

/** Leaving something out is in the Testbook; it is not a wrong idea. */
private val NOT_A_WRONG_IDEA = setOf(MistakeKind.MISSING, MistakeKind.NOT_ANSWERED)

/** What followed each mistake (T10.4.2): a right answer without help corrects it, the same mistake later undoes that. */
fun mistakeHistory(
    concepts: List<StudyConcept>,
    evidence: List<Evidence>,
): List<MistakeHistory> {
    val by = evidence.filterNot { it.removed }.groupBy { it.conceptId }
    return concepts
        .flatMap { concept ->
            val answers = by[concept.id].orEmpty().filter { it.share != null }.sortedBy { it.at }
            val kinds = answers.flatMap { it.mistakes }.distinct().filterNot { it in NOT_A_WRONG_IDEA }
            kinds.map { history(concept, it, answers) }
        }.sortedByDescending { it.lastAt }
}

private fun history(
    concept: StudyConcept,
    kind: MistakeKind,
    answers: List<Evidence>,
): MistakeHistory {
    var times = 0
    var corrections = 0
    var status = MistakeStatus.OPEN
    var last = 0L
    answers.forEach {
        if (kind in it.mistakes) {
            status = if (corrections > 0) MistakeStatus.BACK else MistakeStatus.OPEN
            times++
            last = it.at
        } else if (times > 0 && status != MistakeStatus.CORRECTED && putsRight(it)) {
            status = MistakeStatus.CORRECTED
            corrections++
        }
    }
    return MistakeHistory(concept, kind, times, corrections, status, last)
}

private fun putsRight(answer: Evidence) = answer.share!! >= RIGHT && !answer.helped && answer.source != EvidenceSource.CARD

/** Only mistakes about what [text] is about, and only those still standing (T10.4.3). */
fun relevantMistakes(
    text: String,
    history: List<MistakeHistory>,
): List<MistakeHistory> {
    val about = mentioned(text, history.map { it.concept }.distinct()).map { it.id }.toSet()
    return history.filter { it.concept.id in about && it.status != MistakeStatus.CORRECTED }
}
