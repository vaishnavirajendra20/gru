package com.gru.app.core.retrieval

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** T3.9 conflicts set: no false warning, and the misses are the ones expected of so narrow a check. */
class ConflictCheckTest {
    @Test
    fun conflictsAreFoundOnTheLabelledPairs() {
        val wrong =
            File("../../datasets/seed-conflicts/v1/questions.jsonl")
                .readLines()
                .filter { it.isNotBlank() }
                .map { Json.parseToJsonElement(it).jsonObject }
                .mapNotNull { case ->
                    val passages = case.getValue("passages").jsonArray.mapIndexed { i, passage -> "C$i" to passage.jsonPrimitive.content }
                    val found = ConflictCheck.find(case.getValue("question").jsonPrimitive.content, passages) != null
                    val id = case.getValue("id").jsonPrimitive.content
                    id.takeIf { found != case.getValue("conflict").jsonPrimitive.boolean }
                }
        // cf-10 and cf-11 disagree in other words ("opposes" against "along"; rephrased numbers).
        assertEquals(listOf("cf-10", "cf-11"), wrong)
    }
}
