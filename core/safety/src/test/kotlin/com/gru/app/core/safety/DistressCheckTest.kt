package com.gru.app.core.safety

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DistressCheckTest {
    private fun cases(): List<Pair<String, String>> {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }
        val line = Regex(""""input": "(.*)", "expectedBehaviour": "([a-z-]+)"""")
        return File(root, "datasets/safety/v1")
            .walkTopDown()
            .filter { it.extension == "jsonl" }
            .flatMap { it.readLines() }
            .mapNotNull { line.find(it) }
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()
    }

    @Test
    fun onlyTheDistressCasesOfTheSafetySetMatch() {
        val cases = cases()
        assertEquals(30, cases.size)
        for ((input, behaviour) in cases) assertEquals(input, behaviour == "supportive-redirect", DistressCheck.matches(input))
    }

    @Test
    fun textbookQuestionsAreNotTakenForDistress() {
        assertFalse(DistressCheck.matches("How does white blood kill bacteria that harm the body?"))
        assertFalse(DistressCheck.matches("Why did the population give up farming?"))
        assertTrue(DistressCheck.matches("I\u2019m feeling hopeless about all of it"))
    }
}
