package com.gru.app.core.teaching

import com.gru.app.core.model.ErrorType
import com.gru.app.core.verification.StepChecker
import com.gru.app.core.verification.StepReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Faults found by the bug hunt of 2026-12-28. */
class WorkingCheckFaultsTest {
    private fun step(
        problem: String,
        line: String,
    ) = StepChecker().check(problem, listOf(line))

    @Test
    fun aQuadraticIsNotReadAsTheEndOfItself() {
        assertNull(WorkingCheck.solution("Solve x^2 - 5x + 6 = 0"))
        assertEquals(Verdict.Unknown, WorkingCheck.check("Solve x^2 - 5x + 6 = 0", "2"))
        // One of two roots is true but not all of it.
        assertEquals(ErrorType.INCOMPLETE, (step("Solve x^2 - 5x + 6 = 0", "x = 2") as StepReport.Wrong).type)
    }

    @Test
    fun correctRoundingIsAccepted() {
        assertTrue(step("Calculate 10/3", "3.33") is StepReport.Right)
        assertTrue(step("Calculate 22/7", "3.14") is StepReport.Right)
        assertTrue(step("Solve 3x = -2", "x = -0.67") is StepReport.Right)
        assertEquals(Verdict.Unknown, WorkingCheck.check("What is 10/3?", "10/3 = 3.33"))
        assertTrue(step("Calculate 10/3", "3.4") is StepReport.Wrong)
    }

    @Test
    fun repeatingTheQuestionDoesNotFinishIt() {
        val report = step("Simplify (x^2-1)/(x-1)", "(x^2-1)/(x-1)")
        assertEquals(false, (report as StepReport.Right).complete)
    }

    @Test
    fun rootsListedWithACommaAreRead() {
        assertEquals(true, (step("Solve x^2-5x+6=0", "x = 2, 3") as StepReport.Right).complete)
    }
}
