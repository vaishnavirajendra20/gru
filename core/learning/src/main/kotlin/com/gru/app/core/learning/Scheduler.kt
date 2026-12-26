package com.gru.app.core.learning

import com.gru.app.core.model.RevisionItem
import kotlin.math.roundToInt

private const val DAY = 86_400_000L
private const val SECOND_GAP = 3
private const val GROWTH = 2.5f
private const val HARD_GROWTH = 1.2f
private const val LONGEST = 180

/** How the student says the recall went. */
enum class Grade { AGAIN, HARD, GOOD }

/**
 * The next time to come back to [item] (T10.6.1): a simple expanding gap, after SM-2 without its per-card ease. Right
 * gives 1, then 3, then two and a half times the last gap; with difficulty the gap barely grows; wrong starts again
 * tomorrow. With an exam [daysToExam] away, no gap is longer than half the time left.
 */
fun reviewed(
    item: RevisionItem,
    grade: Grade,
    now: Long,
    daysToExam: Int? = null,
): RevisionItem {
    val days =
        when (grade) {
            Grade.AGAIN -> {
                1
            }

            Grade.HARD -> {
                (item.intervalDays * HARD_GROWTH).roundToInt().coerceAtLeast(1)
            }

            Grade.GOOD -> {
                when (item.streak) {
                    0 -> 1
                    1 -> SECOND_GAP
                    else -> (item.intervalDays * GROWTH).roundToInt()
                }
            }
        }
    val most = daysToExam?.let { (it / 2).coerceAtLeast(1) } ?: LONGEST
    val gap = minOf(days, most, LONGEST)
    return item.copy(
        due = now + gap * DAY,
        intervalDays = gap,
        streak =
            when (grade) {
                Grade.AGAIN -> 0
                Grade.HARD -> item.streak
                Grade.GOOD -> item.streak + 1
            },
        lapses = item.lapses + if (grade == Grade.AGAIN) 1 else 0,
        reviewedAt = now,
    )
}

/** How right a self-marked recall counts as, in the learning record. */
val Grade.share
    get() =
        when (this) {
            Grade.AGAIN -> 0f
            Grade.HARD -> HALF_RIGHT
            Grade.GOOD -> 1f
        }

private const val HALF_RIGHT = 0.5f

/** Puts an item off without saying anything about how well it is known (T10.6.2). */
fun postponed(
    item: RevisionItem,
    days: Int,
    now: Long,
) = item.copy(due = now + days * DAY)
