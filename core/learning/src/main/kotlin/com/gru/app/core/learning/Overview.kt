package com.gru.app.core.learning

import com.gru.app.core.model.EvidenceSource

/** Fewer unhelped answers than this in each half and no direction is shown. */
private const val FEWEST_EACH = 3
private const val MOST_TESTS = 5

/** One marked test, as marks out of marks. */
data class TestScore(
    val at: Long,
    val marks: Int,
    val outOf: Int,
)

/** Right answers without help, in the older half of those given and in the newer half. */
data class Trend(
    val earlierRight: Int,
    val earlierOf: Int,
    val laterRight: Int,
    val laterOf: Int,
)

/** The record in counts (T10.10.1): nothing here is a score or a percentage. */
data class Overview(
    val practised: Int,
    val needsRevision: Int,
    val shown: Int,
    /** Null until there are enough answers of the student's own to say anything. */
    val trend: Trend?,
    /** The last few marked tests, oldest first. */
    val tests: List<TestScore>,
)

fun overview(
    topics: List<Topic>,
    scores: List<TestScore>,
): Overview {
    val own =
        topics
            .flatMap { it.evidence }
            .filter { it.share != null && !it.helped && it.source != EvidenceSource.CARD }
            .sortedBy { it.at }
    val half = own.size / 2
    val trend =
        if (half < FEWEST_EACH) {
            null
        } else {
            val earlier = own.take(half)
            val later = own.drop(half)
            Trend(earlier.count { it.share!! >= RIGHT }, earlier.size, later.count { it.share!! >= RIGHT }, later.size)
        }
    return Overview(
        practised = topics.count { it.answered > 0 },
        needsRevision = topics.count { it.mastery.state == MasteryState.NEEDS_REVISION },
        shown =
            topics.count {
                it.mastery.state == MasteryState.DEMONSTRATED || it.mastery.state == MasteryState.DEMONSTRATED_NEW_CONTEXT
            },
        trend = trend,
        tests = scores.filter { it.outOf > 0 }.sortedBy { it.at }.takeLast(MOST_TESTS),
    )
}
