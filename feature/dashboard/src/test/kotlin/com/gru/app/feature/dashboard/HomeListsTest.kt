package com.gru.app.feature.dashboard

import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.Notebook
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DAY = 86_400_000L

class HomeListsTest {
    private fun goal(
        title: String,
        inDays: Int?,
    ) = LearningGoal(title, title, inDays?.let { it * DAY + NOW }, 0, 0)

    @Test
    fun theNearestExamComesFirstAndAPastOneIsLeftOff() {
        val shown = upcomingOf(listOf(goal("Undated", null), goal("Later", 9), goal("Past", -3), goal("Soon", 2)), NOW)
        assertEquals(listOf("Soon", "Later", "Undated"), shown.map { it.title })
        assertEquals(listOf(2, 9, null), shown.map { it.daysLeft })
    }

    @Test
    fun notebooksOpenedLatelyComeFirstAndOnlyAFewAreShown() {
        val all = listOf("a", "b", "c", "d", "e").map { Notebook(it, it) }
        assertEquals(listOf("d", "b", "a", "c"), recentNotebooks(all, listOf("d", "gone", "b")).map { it.id })
    }

    private companion object {
        const val NOW = 100 * DAY
    }
}
