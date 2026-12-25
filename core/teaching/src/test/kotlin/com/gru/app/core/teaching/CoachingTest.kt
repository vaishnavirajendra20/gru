package com.gru.app.core.teaching

import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.retrieval.GroundedResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val SOLUTION = GroundedResult.Guided("x = 4", 6)

class CoachingTest {
    private val coaching = Coaching()
    private val fresh = StudentAttempt("d", "Solve 2x = 8")

    @Test
    fun aSolutionIsAlwaysGivenAndOnlyTheThirdUntriedOneCarriesASuggestion() {
        val shown = List(6) { coaching.after(fresh, HelpMove.SHOW, SOLUTION) as GroundedResult.Guided }
        assertTrue(shown.all { it.text.startsWith("x = 4") })
        assertEquals(listOf(2, 5), shown.indices.filter { shown[it] != SOLUTION })
    }

    @Test
    fun havingTriedResetsTheCount() {
        repeat(2) { coaching.after(fresh, HelpMove.SHOW, SOLUTION) }
        coaching.after(fresh, HelpMove.CHECK, SOLUTION)
        assertEquals(SOLUTION, coaching.after(fresh, HelpMove.SHOW, SOLUTION))
    }

    @Test
    fun everyThirdProblemSolvedAsksForALookBack() {
        val right = GroundedResult.Guided("That is right.", 1, practice = "Solve 4x = 16")
        val made = List(3) { coaching.after(fresh, HelpMove.CHECK, right) as GroundedResult.Guided }
        assertEquals(listOf(false, false, true), made.map { "key step" in it.text })
    }
}
