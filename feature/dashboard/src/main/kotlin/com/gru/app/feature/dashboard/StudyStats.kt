package com.gru.app.feature.dashboard

import com.gru.app.core.model.StudyDay

private const val WEEK = 7
private const val MINUTE = 60L

// A day counts as studied from one minute, so that glancing at a page does not.
private const val STUDIED_FROM = MINUTE

// The daily goal the app works out: what is usual for this student and a little more.
private const val GOAL_AT_FIRST = 10
private const val GOAL_MOST = 60
private const val GOAL_STEP = 5
private const val GOAL_LOOKS_BACK = 28
private const val GOAL_FROM_DAYS = 7
private const val GOAL_NEEDS_DAYS = 3

/** The limits of a goal the student sets by hand, and how far one tap moves it. */
internal const val OWN_GOAL_LEAST = 5
internal const val OWN_GOAL_MOST = 120
internal const val OWN_GOAL_STEP = GOAL_STEP

private const val HOUR = 3600L

/** Marks of how much has been studied in all. They are never taken back, and no run of days is needed. */
enum class Achievement(
    internal val days: Int = 0,
    internal val seconds: Long = 0,
) {
    FIRST_DAY(days = 1),
    SEVEN_DAYS(days = 7),
    FIVE_HOURS(seconds = 5 * HOUR),
    THIRTY_DAYS(days = 30),
    TWENTY_FIVE_HOURS(seconds = 25 * HOUR),
}

/** What Home shows of the time studied, in whole minutes. */
data class StudyWeek(
    val today: Int = 0,
    val goal: Int = GOAL_AT_FIRST,
    /** True when the student set the goal. */
    val ownGoal: Boolean = false,
    /** The last seven days, oldest first, ending today. */
    val minutes: List<Int> = List(WEEK) { 0 },
    val firstDay: Long = 0,
    val total: Int = 0,
    /** Days studied among the seven. */
    val days: Int = 0,
    val earned: List<Achievement> = emptyList(),
    val next: Achievement? = Achievement.FIRST_DAY,
) {
    /** Over the days studied only; days off do not pull it down. */
    val average: Int get() = if (days == 0) 0 else total / days
}

fun studyWeek(
    all: List<StudyDay>,
    today: Long,
    chosen: Int?,
): StudyWeek {
    val seconds = all.associate { it.day to it.seconds }
    val first = today - WEEK + 1
    val week = (first..today).map { seconds[it] ?: 0 }
    val studied = all.count { it.seconds >= STUDIED_FROM }
    val ever = all.sumOf { it.seconds }
    val (earned, later) = Achievement.entries.partition { studied >= it.days && ever >= it.seconds }
    return StudyWeek(
        today = ((seconds[today] ?: 0) / MINUTE).toInt(),
        goal = chosen ?: usualGoal(all, today),
        ownGoal = chosen != null,
        minutes = week.map { (it / MINUTE).toInt() },
        firstDay = first,
        total = (week.sum() / MINUTE).toInt(),
        days = week.count { it >= STUDIED_FROM },
        earned = earned,
        next = later.firstOrNull(),
    )
}

/**
 * The middle one of the last days studied, a step more, between 10 and 60 minutes. Today is left out, so that the goal
 * stays put through the day. It rises a little at a time and comes down by itself when less is studied.
 */
private fun usualGoal(
    all: List<StudyDay>,
    today: Long,
): Int {
    val recent =
        all
            .filter { it.day in today - GOAL_LOOKS_BACK until today && it.seconds >= STUDIED_FROM }
            .sortedBy { it.day }
            .takeLast(GOAL_FROM_DAYS)
            .map { (it.seconds / MINUTE).toInt() }
            .sorted()
    if (recent.size < GOAL_NEEDS_DAYS) return GOAL_AT_FIRST
    val more = recent[recent.size / 2] + GOAL_STEP
    return (more / GOAL_STEP * GOAL_STEP).coerceIn(GOAL_AT_FIRST, GOAL_MOST)
}
