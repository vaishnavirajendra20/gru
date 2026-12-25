package com.gru.app.core.verification

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The chemistry module passes its dataset (plan Part 6.8). */
class ChemistryDatasetTest {
    @Test
    fun everyCaseIsAnsweredAsExpected() {
        val cases =
            File("../../datasets/chemistry/v1/cases.jsonl")
                .readLines(Charsets.UTF_8)
                .filter { it.isNotBlank() }
                .map { line -> Json.parseToJsonElement(line).jsonObject.mapValues { it.value.jsonPrimitive.content } }
        val runner = ToolRunner(timeoutMs = 5000)
        val wrong =
            cases.mapNotNull { case ->
                val result =
                    MathExtractor
                        .find(case.getValue("question"))
                        ?.let(runner::run)
                        ?.takeIf { it.verified }
                        ?.result
                        .orEmpty()
                "${case["id"]}: $result".takeIf { result != case["expectedResult"] }
            }
        assertEquals(emptyList<String>(), wrong)
    }
}
