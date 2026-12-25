package com.gru.app.core.verification

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ROUNDS = 20
private const val BUDGET_MS = 50.0

/** Time per problem of the verified-math set on the device (plan T6.2.2, check Q-005). */
class EngineTimingTest {
    @Test
    fun aProblemIsCheckedWithinTheBudget() {
        val engine = ExactEngine()
        val problems =
            InstrumentationRegistry
                .getInstrumentation()
                .context.assets
                .open("problems.jsonl")
                .bufferedReader()
                .readLines()
                .filter(String::isNotBlank)
                .map { Regex(""""problem": "([^"]*)"""").find(it)!!.groupValues[1] }

        fun work(problem: String) =
            when {
                problem.startsWith("Solve ") -> engine.solve(listOf(problem.removePrefix("Solve ").removeSuffix(".")))
                problem.startsWith("Differentiate") -> engine.differentiate(problem.substringAfter("= ").removeSuffix("."))
                problem.startsWith("Work out ") -> engine.evaluate(problem.removePrefix("Work out ").removeSuffix("."))
                else -> engine.integrate(problem.substringAfter("of (").substringBefore(") dx"), "x", "0", "4")
            }
        problems.forEach { work(it) }
        val times =
            (1..ROUNDS)
                .flatMap {
                    problems.map { problem ->
                        val start = System.nanoTime()
                        assertTrue(problem, work(problem) is MathResult.Found)
                        (System.nanoTime() - start) / 1_000_000.0
                    }
                }.sorted()
        println("ENGINE p50=${times[times.size / 2]} ms p99=${times[times.size * 99 / 100]} ms n=${times.size}")
        assertTrue(times[times.size * 99 / 100] <= BUDGET_MS)
    }
}
