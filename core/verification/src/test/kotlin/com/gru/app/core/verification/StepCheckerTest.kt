package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StepCheckerTest {
    private val checker = StepChecker()
    private val folder =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private fun wrong(
        problem: String,
        vararg steps: String,
    ) = checker.check(problem, steps.toList()) as? StepReport.Wrong

    private fun right(
        problem: String,
        vararg steps: String,
    ) = checker.check(problem, steps.toList()) as? StepReport.Right

    @Test
    fun everyWrongStepOfTheDatasetIsFoundAndNoRightOne() {
        val missed = mutableListOf<String>()
        for (line in File(folder, "datasets/verified-math/v1/problems.jsonl").readLines().filter(String::isNotBlank)) {
            val id = Regex(""""id": "([^"]*)"""").find(line)!!.groupValues[1]
            val problem = Regex(""""problem": "([^"]*)"""").find(line)!!.groupValues[1]
            val steps =
                Regex(""""solutionSteps": \[(.*?)], "expected""")
                    .find(line)!!
                    .groupValues[1]
                    .let { Regex(""""([^"]*)"""").findAll(it).map { m -> m.groupValues[1] }.toList() }
            val expected =
                Regex(""""stepError": \{"index": (\d+)""")
                    .find(line)
                    ?.groupValues
                    ?.get(1)
                    ?.toInt()
            val report = checker.check(problem, steps)
            val found = (report as? StepReport.Wrong)?.index
            if (found != expected || (expected == null && report !is StepReport.Right)) missed += "$id $report"
        }
        assertEquals("", missed.joinToString("\n"))
    }

    @Test
    fun namesTheSlip() {
        assertEquals(ErrorType.SIGN, wrong("Solve 2x + 3 = 11", "2x = 11 + 3", "x = 7")?.type)
        assertEquals(ErrorType.DISTRIBUTION, wrong("Solve 3(x + 2) = 15", "3x + 2 = 15")?.type)
        assertEquals(ErrorType.DISTRIBUTION, wrong("Expand (x + 1)^2", "x^2 + 1")?.type)
        assertEquals(ErrorType.CANCELLATION, wrong("Simplify (x + 2)/2", "x")?.type)
        assertEquals(ErrorType.ARITHMETIC, wrong("Solve 4x = 20", "x = 20/4 = 6")?.type)
        assertEquals(ErrorType.WRONG_FORMULA, wrong("Differentiate x^3", "x^2")?.type)
        assertEquals(ErrorType.INCOMPLETE, wrong("Solve x^2 = 3x", "x = 3")?.type)
        assertEquals(1, wrong("Make t the subject of v = u + a t", "v - u = a t", "t = (v - u) a")?.index)
    }

    @Test
    fun acceptsOtherMethodsAndRounding() {
        assertTrue(right("Solve x^2 + 12x + 32 = 0", "(x + 6)^2 = 4", "x + 6 = ±2", "x = -4 or x = -8")!!.complete)
        assertTrue(right("Solve x^2 - 5x + 6 = 0", "(x - 2)(x - 3) = 0", "x = 2", "x = 3")!!.complete)
        assertTrue(right("Solve 3x = 1", "x = 0.333")!!.complete)
        assertTrue(right("Make t the subject of v = u + a t", "a t = v - u", "t = v/a - u/a")!!.complete)
        assertTrue(!right("Solve 2x + 3 = 11", "2x = 8")!!.complete)
    }

    @Test
    fun asksWhenItCannotTellAndStaysOutOfProse() {
        assertTrue(checker.check("Solve 2x = 1", listOf("x = 1/2x")) is StepReport.Unclear)
        assertTrue(checker.check("Solve x^5 - x + 1 = 0", listOf("x = 2")) == null)
        assertNull(checker.check("What is inertia?", listOf("a body keeps moving")))
    }
}
