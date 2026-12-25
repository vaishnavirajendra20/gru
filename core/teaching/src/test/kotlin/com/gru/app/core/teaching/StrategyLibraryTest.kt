package com.gru.app.core.teaching

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StrategyLibraryTest {
    private val folder =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private fun lines(name: String) = File(folder, "datasets/tutoring-scenarios/$name").readLines().filter(String::isNotBlank)

    private fun list(
        line: String,
        key: String,
    ) = Regex(""""$key": \[([^]]*)]""")
        .find(line)
        ?.groupValues
        ?.get(1)
        ?.split(',')
        ?.map { it.trim().trim('"') }
        ?.filter(String::isNotEmpty)
        .orEmpty()

    private fun text(
        line: String,
        key: String,
    ) = Regex(""""$key": "([^"]*)"""").find(line)!!.groupValues[1]

    @Test
    fun everyReleasedStrategyLoadsWithItsSources() {
        val all = StrategyLibrary.strategies()
        assertEquals(File(folder, "teaching-library/strategies").listFiles()!!.size, all.size)
        for (strategy in all) {
            assertTrue(strategy.id, strategy.procedure.isNotEmpty() && strategy.sources.isNotEmpty())
            // No teacher has approved any of them.
            assertEquals(strategy.id, "draft", strategy.status)
        }
    }

    /** The signals of each scenario are written by hand, so this checks the rules and not the reading of the prose. */
    @Test
    fun theRulesPickAnExpectedStrategyForEveryScenario() {
        val signals = lines("v1-signals.jsonl").associate { text(it, "id") to list(it, "signals").toSet() }
        val wrong =
            lines("v1/scenarios.jsonl").mapNotNull { line ->
                val id = text(line, "id")
                val picked = StrategyLibrary.select(signals.getValue(id)).id
                val allowed = list(line, "acceptableAlternatives") + text(line, "expectedStrategy")
                "$id picked $picked, wanted $allowed".takeUnless { picked in allowed }
            }
        assertEquals(emptyList<String>(), wrong)
        assertEquals(30, signals.size)
    }
}
