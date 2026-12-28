package com.gru.app.feature.dashboard

import com.gru.app.core.model.StudyDay
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TODAY = 1_000L

class StudyStatsTest {
    private fun day(
        ago: Int,
        minutes: Int,
    ) = StudyDay(TODAY - ago, minutes * 60L)

    @Test
    fun nothingStudiedStartsAtTenMinutes() {
        val week = studyWeek(emptyList(), TODAY, null)
        assertEquals(10, week.goal)
        assertEquals(List(7) { 0 }, week.minutes)
        assertEquals(0, week.average)
        assertEquals(Achievement.FIRST_DAY, week.next)
    }

    @Test
    fun theWeekIsTheSevenDaysEndingToday() {
        val week = studyWeek(listOf(day(7, 99), day(6, 20), day(0, 10)), TODAY, null)
        assertEquals(listOf(20, 0, 0, 0, 0, 0, 10), week.minutes)
        assertEquals(30, week.total)
        assertEquals(2, week.days)
        assertEquals(15, week.average)
    }

    @Test
    fun theGoalIsALittleOverWhatIsUsualAndComesDownAgain() {
        assertEquals(25, studyWeek(listOf(day(1, 20), day(2, 22), day(3, 90)), TODAY, null).goal)
        assertEquals(10, studyWeek(listOf(day(1, 6), day(2, 4), day(3, 5)), TODAY, null).goal)
        assertEquals(60, studyWeek(listOf(day(1, 200), day(2, 180), day(3, 90)), TODAY, null).goal)
    }

    @Test
    fun todayDoesNotMoveTheGoal() {
        assertEquals(10, studyWeek(listOf(day(0, 120), day(1, 30), day(2, 30)), TODAY, null).goal)
    }

    @Test
    fun aGoalOfOnesOwnIsKept() {
        val week = studyWeek(listOf(day(1, 50), day(2, 50), day(3, 50)), TODAY, 15)
        assertEquals(15, week.goal)
        assertEquals(true, week.ownGoal)
    }

    @Test
    fun aGlanceIsNotADayOfStudy() {
        val week = studyWeek(listOf(StudyDay(TODAY, 30)), TODAY, null)
        assertEquals(0, week.days)
        assertEquals(emptyList<Achievement>(), week.earned)
    }

    @Test
    fun marksStayHoweverLongAgo() {
        val week = studyWeek(listOf(day(400, 400)), TODAY, null)
        assertEquals(listOf(Achievement.FIRST_DAY, Achievement.FIVE_HOURS), week.earned)
        assertEquals(Achievement.SEVEN_DAYS, week.next)
    }
}
