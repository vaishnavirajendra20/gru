package com.gru.app.core.verification

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallTest {
    private val runner = ToolRunner()

    private fun parsed(json: String) = toolRequest(Json.parseToJsonElement(json).jsonObject)

    private fun answer(question: String) = MathExtractor.find(question)?.let { runner.run(it).result }

    @Test
    fun malformedCallsAreRefusedWhole() {
        for (bad in listOf(
            """{"tool":"run_code","expression":"1"}""",
            """{"tool":"evaluate"}""",
            """{"tool":"evaluate","expression":"1","path":"/etc"}""",
            """{"tool":"evaluate","expression":["1"]}""",
            """{"tool":"evaluate","expression":"${"1+".repeat(150)}1"}""",
            """{"expression":"1"}""",
        )) {
            assertNull(bad, parsed(bad))
        }
        assertEquals("4", runner.run(parsed("""{"tool":"EVALUATE","expression":"2+2","variable":""}""")!!).result)
    }

    @Test
    fun questionsInSoManyWordsAreRead() {
        assertEquals("x = 4", answer("Can you solve 2x + 3 = 11?"))
        assertEquals("x = 2, y = 1", answer("Solve x + y = 3 and x - y = 1."))
        assertEquals("t = (v - u)/a", answer("Make t the subject of v = u + at"))
        assertEquals("3x^2", answer("Differentiate f(x) = x^3"))
        assertEquals("8/3", answer("Find the integral of x^2 dx from 0 to 2"))
        assertEquals("x^2 + 2x + 1", answer("Expand (x+1)^2, please"))
        assertEquals("1", answer("What is the limit of sin x / x as x -> 0?"))
        assertEquals("41/36", answer("What is 2/9 + 11/12?"))
        assertEquals("x = 3", answer("3x = 9"))
    }

    @Test
    fun proseIsNotReadAsMaths() {
        for (prose in listOf(
            "What is inertia?",
            "Solve the problem of friction",
            "What is the speed of light?",
            "Simplify the explanation",
            "Find me an example",
            "Why does 2 + 2 = 4 matter to us",
            "What is 7?",
            "Differentiate between speed and velocity",
        )) {
            assertNull(prose, MathExtractor.find(prose))
        }
    }

    @Test
    fun slowOrImpossibleWorkIsNotClaimed() {
        val slow = ToolRunner(timeoutMs = 0).run(ToolRequest(ToolName.SIMPLIFY, mapOf("expression" to "(a+b+c+d)^14")))
        assertFalse(slow.verified)
        val refused = runner.run(ToolRequest(ToolName.EVALUATE, mapOf("expression" to "1/0")))
        assertFalse(refused.verified)
        assertTrue(refused.result.isEmpty())
    }
}
