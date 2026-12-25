package com.gru.app.core.handwriting

import com.gru.app.core.model.PageBox
import com.gru.app.core.model.ReadLine
import com.gru.app.core.model.Reading
import com.gru.app.core.model.ReadingKind
import com.gru.app.core.verification.StepChecker
import com.gru.app.core.verification.StepReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Handwritten solutions as they come from the reader: right, with a wrong step, and unclear (plan Part 8.9). */
class WorkingTest {
    private fun reading(vararg lines: String) =
        Reading(
            "r",
            ReadingKind.MATHS,
            lines.map { ReadLine(emptyList(), PageBox(0f, 0f, 1f, 1f), it, 1f) },
            "test",
            0,
            confirmed = true,
        )

    private fun check(
        reading: Reading,
        problem: String,
    ): Pair<Working, StepReport?> {
        val working = working(reading, problem = 0)
        return working to StepChecker().check(problem, working.steps)
    }

    @Test
    fun aRightSolutionHasNoWrongStep() {
        val (_, report) = check(reading("2 x + 3 = 7", "2 x = 4", "x = 2"), "Solve 2x+3=7")

        assertTrue(report is StepReport.Right && report.complete)
    }

    @Test
    fun theFirstWrongStepIsFoundOnItsOwnLine() {
        val (working, report) = check(reading("3 x - 4 = 11", "3 x = 7", "x = \\frac { 7 } { 3 }"), "Solve 3x-4=11")

        assertTrue(report is StepReport.Wrong)
        assertEquals(1, working.line((report as StepReport.Wrong).line))
    }

    @Test
    fun aLineThatCannotBeTypedIsLeftOutAndSaidSo() {
        val (working, _) = check(reading("2 x = 4", "\\int x d x", "x = 2", ""), "Solve 2x=4")

        assertEquals(listOf("x=2"), working.steps)
        assertEquals(listOf(2), working.lineOf)
        assertEquals(listOf(1, 3), working.skipped)
    }

    @Test
    fun aWrongLineIsNamedAsTheStudentCountsIt() {
        assertEquals("Line 3 is the first that does not hold.", asWritten("Line 2 is the first that does not hold.", 2))
        assertEquals("A sign has changed.", asWritten("A sign has changed.", 2))
    }

    @Test
    fun anEquationAloneIsAProblemToSolve() {
        assertEquals("Solve x^(2)=4", asProblem("x^(2)=4"))
        assertEquals("Find x if 2x=4", asProblem("Find x if 2x=4"))
    }

    @Test
    fun whatTheStudentCorrectedIsWhatIsChecked() {
        val read = reading("2 x = 4", "x = 7")
        val corrected = read.copy(lines = listOf(read.lines[0], read.lines[1].copy(corrected = "x=2")))

        assertEquals(listOf("x=2"), working(corrected, problem = 0).steps)
    }
}
