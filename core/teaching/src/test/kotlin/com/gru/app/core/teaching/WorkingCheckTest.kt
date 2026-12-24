package com.gru.app.core.teaching

import com.gru.app.core.model.ErrorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PROBLEM = "Solve 2x + 6 = 14"

class WorkingCheckTest {
    private fun wrong(work: String) = (WorkingCheck.check(PROBLEM, work) as Verdict.Wrong).finding

    @Test
    fun rightWorkingAndARightValueAreSaidToBeRight() {
        for (work in listOf("4", "x = 4", "2x = 14 - 6 = 8, so x = 4")) {
            assertTrue(work, WorkingCheck.check(PROBLEM, work) is Verdict.Right)
        }
    }

    @Test
    fun theFirstWrongLineIsNamed() {
        assertEquals("2x = 14 + 6", wrong("2x = 14 + 6\nx = 10").location)
        assertEquals(ErrorType.LOGIC, wrong("x = 5").type)
        assertEquals(ErrorType.ARITHMETIC, wrong("14 - 6 = 9, then x = 4").type)
    }

    @Test
    fun arithmeticIsCheckedWithoutAnEquation() {
        val verdict = WorkingCheck.check("I think 3 * 4 = 14", "I think 3 * 4 = 14")
        assertEquals(ErrorType.ARITHMETIC, (verdict as Verdict.Wrong).finding.type)
        assertEquals(Verdict.Unknown, WorkingCheck.check("I think 2 + 3 * 4 = 14", "I think 2 + 3 * 4 = 14"))
    }

    @Test
    fun whatCannotBeCalculatedIsLeftAlone() {
        for (work in listOf("x^2 = 9", "the force doubles", "2y = 8", "F = 2a", "v2 = 9", "5 kg * 2 = 10", "2(x + 3) = 8")) {
            assertEquals(work, Verdict.Unknown, WorkingCheck.check(PROBLEM, work))
        }
    }
}
