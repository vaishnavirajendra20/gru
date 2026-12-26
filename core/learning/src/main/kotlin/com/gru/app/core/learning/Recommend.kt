package com.gru.app.core.learning

import com.gru.app.core.model.LearningGoal

private const val DAY = 86_400_000L
private const val EXAM_NEAR_DAYS = 30
private const val DAYS_PER_POINT = 10f
private const val MOST_FOR_AGE = 2f
private const val MUCH = 3f
private const val SOME = 2f
private const val A_LITTLE = 1f

/** Why a topic is put forward, with how much it counts. */
enum class Reason(
    val weight: Float,
) {
    MISTAKE(MUCH),
    SLIPPED(MUCH),
    STALE(SOME),
    SEEMS_HARD(SOME),
    NOT_YET_SHOWN(A_LITTLE),
    NEEDED_BY_OTHER(A_LITTLE),
    EXAM(SOME),
}

/** A topic worth revising and why, so that the student can judge (T10.6.2). */
data class Recommendation(
    val topic: Topic,
    val reasons: List<Reason>,
    val score: Float,
)

/** Whole days from [now] to the exam; null when it has none or is past. */
fun daysTo(
    goal: LearningGoal,
    now: Long,
): Int? = goal.examDate?.let { ((it - now + DAY - 1) / DAY).toInt() }?.takeIf { it >= 0 }

object Recommender {
    /**
     * What to revise, most useful first. A topic only come across is left out: there is nothing to revise yet. A goal
     * whose words name a topic raises it, more when its exam is close or it is marked important.
     */
    fun recommend(
        topics: List<Topic>,
        mistakes: List<MistakeHistory>,
        graph: ConceptGraph,
        goals: List<LearningGoal>,
        now: Long,
    ): List<Recommendation> {
        val concepts = topics.map { it.concept }
        val repeated = mistakes.filter { it.recurring }.map { it.concept.id }.toSet()
        val wanted =
            goals
                .filter { goal -> goal.priority > 0 || daysTo(goal, now).let { it != null && it <= EXAM_NEAR_DAYS } }
                .flatMap { mentioned(it.title, concepts, Int.MAX_VALUE) }
                .map { it.id }
                .toSet()
        val weak = topics.filter { isWeak(it) || it.concept.id in repeated }.map { it.concept.id }.toSet()
        val needed = weak.flatMap { graph.prerequisites(it) }.map { it.from }.toSet()
        return topics
            .filter { it.mastery.state > MasteryState.ENCOUNTERED }
            .mapNotNull { topic ->
                val id = topic.concept.id
                val reasons = reasons(topic, id in repeated, id in needed, id in wanted)
                if (reasons.isEmpty()) return@mapNotNull null
                val age = ((now - topic.lastSeen) / DAY / DAYS_PER_POINT).coerceIn(0f, MOST_FOR_AGE)
                Recommendation(topic, reasons, reasons.sumOf { it.weight.toDouble() }.toFloat() + age)
            }.sortedWith(compareByDescending<Recommendation> { it.score }.thenBy { it.topic.concept.id })
    }

    private fun isWeak(topic: Topic) = topic.seemsHard || topic.mastery.state == MasteryState.NEEDS_REVISION

    private fun reasons(
        topic: Topic,
        repeated: Boolean,
        needed: Boolean,
        wanted: Boolean,
    ): List<Reason> {
        val state = topic.mastery.state
        val shown = state >= MasteryState.DEMONSTRATED && state != MasteryState.NEEDS_REVISION
        return listOfNotNull(
            Reason.MISTAKE.takeIf { repeated },
            Reason.SLIPPED.takeIf { state == MasteryState.NEEDS_REVISION && topic.mastery.slipped },
            Reason.STALE.takeIf { state == MasteryState.NEEDS_REVISION && !topic.mastery.slipped },
            Reason.SEEMS_HARD.takeIf { topic.seemsHard },
            Reason.NOT_YET_SHOWN.takeIf { !shown && state != MasteryState.NEEDS_REVISION },
            Reason.NEEDED_BY_OTHER.takeIf { needed && !shown },
            Reason.EXAM.takeIf { wanted },
        )
    }
}
