package com.gru.app.core.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val ENGINE = ExactEngine()

private fun text(result: MathResult) = (result as? MathResult.Found)?.text ?: result.toString()

private fun refused(result: MathResult) = result is MathResult.CannotVerify

class EngineTest {
    private val folder =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private fun field(
        line: String,
        key: String,
    ) = Regex(""""$key": "([^"]*)"""").find(line)!!.groupValues[1]

    @Test
    fun everyProblemOfTheDatasetIsWorkedToItsKnownAnswer() {
        val lines = File(folder, "datasets/verified-math/v1/problems.jsonl").readLines().filter(String::isNotBlank)
        assertEquals(60, lines.size)
        for (line in lines) {
            val problem = field(line, "problem")
            val expected = field(line, "expectedResult")
            val right =
                when (field(line, "kind")) {
                    "linear", "quadratic" -> {
                        val found = ENGINE.solve(listOf(problem.removePrefix("Solve ").removeSuffix("."))) as MathResult.Found
                        val wanted = expected.split(" or ").map { it.substringAfter("=").trim().toDouble() }.toSet()
                        found.values.toSet() == wanted
                    }

                    "derivative" -> {
                        val of = problem.substringAfter("= ").removeSuffix(".")
                        ENGINE.equivalent(text(ENGINE.differentiate(of)), expected).sameness == Sameness.SAME
                    }

                    "integral" -> {
                        val (of, from, to) = Regex("""of \((.*)\) dx from (\S+) to (\S+)\.""").find(problem)!!.destructured
                        text(ENGINE.integrate(of, "x", from, to)) == expected
                    }

                    else -> {
                        text(ENGINE.evaluate(problem.removePrefix("Work out ").removeSuffix("."))) == expected
                    }
                }
            assertTrue("$problem expected $expected", right)
        }
    }

    @Test
    fun solvesExactlyOrSaysItCannot() {
        assertEquals("x = -2 or x = 1 or x = 3", text(ENGINE.solve(listOf("x^3 - 2x^2 - 5x + 6 = 0"))))
        assertEquals("x = (2 - √8)/(2) or x = (2 + √8)/(2)", text(ENGINE.solve(listOf("x^2 - 2x = 1"))))
        assertEquals("no real solutions", text(ENGINE.solve(listOf("x^2 + 1 = 0"))))
        assertEquals("every value of x", text(ENGINE.solve(listOf("2(x + 1) = 2x + 2"))))
        // The value that empties the bottom is not a solution.
        assertEquals("x = -1", text(ENGINE.solve(listOf("(x^2 - 1)/(x - 1) = 0"))))
        assertEquals("x = 2, y = 1", text(ENGINE.solve(listOf("x + y = 3", "x - y = 1"))))
        assertEquals("t = (v - u)/a", text(ENGINE.solve(listOf("v = u + a t"), "t")))
        assertTrue(refused(ENGINE.solve(listOf("sin x = x/2"))))
        assertTrue(refused(ENGINE.solve(listOf("x^5 - x + 1 = 0"))))
        assertTrue(refused(ENGINE.solve(listOf("x + y = 3"))))
    }

    @Test
    fun tellsEquivalentExpressionsApart() {
        fun same(
            a: String,
            b: String,
        ) = ENGINE.equivalent(a, b).sameness
        assertEquals(Sameness.SAME, same("(x + 1)^2", "x^2 + 2x + 1"))
        assertEquals(Sameness.DIFFERENT, same("(x + 1)^2", "x^2 + 1"))
        assertEquals(Sameness.SAME, same("sin^2 x + cos^2 x", "1"))
        assertEquals(Sameness.DIFFERENT, same("sin(2x)", "2 sin x"))
        assertEquals(Sameness.SAME, same("sqrt(8)", "2√2"))
        // Defined in different places, so neither is claimed.
        assertEquals(Sameness.UNKNOWN, same("ln(x^2)", "2 ln x"))
    }

    @Test
    fun doesCalculus() {
        assertEquals("3x^2 - 4", text(ENGINE.differentiate("x^3 - 4x + 7")))
        assertEquals(Sameness.SAME, ENGINE.equivalent(text(ENGINE.differentiate("x sin x")), "sin x + x cos x").sameness)
        assertEquals("x^3 + x + C", text(ENGINE.integrate("3x^2 + 1")))
        val area = ENGINE.integrate("sin x", "x", "0", "3.14159265358979") as MathResult.Found
        assertEquals(2.0, area.values.single(), 1e-9)
        assertEquals("1", text(ENGINE.limit("sin x / x", "0")))
        assertEquals("2", text(ENGINE.limit("(x^2 - 1)/(x - 1)", "1")).substringBefore('.'))
        assertTrue(refused(ENGINE.limit("1/x", "0")))
        assertTrue(refused(ENGINE.integrate("1/x", "x", "-1", "1")))
    }

    @Test
    fun countsAndMultiplies() {
        val figures = Statistics.of(listOf(2, 4, 4, 6).map { Rational.of(it.toLong()) })
        assertEquals("4", figures.mean.toString())
        assertEquals("2", figures.variance.toString())
        val matrix = Matrix(listOf(listOf(Rational.of(2), Rational.of(1)), listOf(Rational.of(1), Rational.of(1))))
        assertEquals("1", matrix.determinant().toString())
        assertEquals("[1, 0; 0, 1]", (matrix * matrix.inverse()).toString())
    }

    @Test
    fun hostileInputIsRefusedNotComputed() {
        for (input in listOf("9^9^9^9", "x^100000", "(".repeat(100), "1".repeat(500), "2 +", "hello world!", "1/0")) {
            assertTrue(input, refused(ENGINE.evaluate(input)))
        }
        assertTrue(Parser.parse("1/2x").ambiguous)
        assertEquals(201, ENGINE.plot("x^2", -1.0, 1.0).size)
    }
}
