package com.gru.app.core.retrieval

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.SearchHit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** T3.7 routing accuracy on the labelled sets, and source diversity. */
class QueryRouterTest {
    private fun records(set: String) =
        File("../../datasets/$set/v1/questions.jsonl")
            .readLines()
            .filter { it.isNotBlank() }
            .map { line -> Json.parseToJsonElement(line).jsonObject.mapValues { it.value } }

    @Test
    fun everyLabelledQuestionTakesItsRoute() {
        val wrong =
            records("seed-routes").mapNotNull {
                val question = it.getValue("question").jsonPrimitive.content
                val wanted = it.getValue("route").jsonPrimitive.content
                val got = QueryRouter.route(question).route.name
                if (got == wanted) null else "$question: $got, not $wanted"
            }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun ordinaryQuestionsAreNotTakenForCountsHistoryPagesOrOverviews() {
        val searched = setOf(Route.CONCEPT, Route.EXACT, Route.DEFINITION, Route.COMPARISON, Route.MULTI_PART)
        val wrong =
            records("seed-retrieval")
                .map { it.getValue("question").jsonPrimitive.content }
                .filterNot { QueryRouter.route(it).route in searched }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun theRoutesCarryWhatToLookFor() {
        assertEquals(listOf("speed", "velocity"), QueryRouter.route("What is the difference between speed and velocity?").queries)
        assertEquals(listOf("momentum"), QueryRouter.route("Where is momentum defined?").queries)
        assertEquals(listOf("\"v = u + at\""), QueryRouter.route("What does v = u + at link?").queries)
        assertEquals(12, QueryRouter.route("What is on page 12?").page)
        assertEquals(Counting.PAGES, QueryRouter.route("How many pages does this file have?").counting)
    }

    @Test
    fun oneDocumentDoesNotCrowdOutTheOthers() {
        val hits =
            listOf("a" to 0, "a" to 1, "a" to 2, "b" to 0).map { (d, p) ->
                SearchHit("t", DocumentChunk(d, 1, p, null, ""), "", 0.0)
            }
        val order = RoutedRetriever.diverse(hits, 2).map { "${it.chunk.documentId}${it.chunk.position}" }
        assertEquals(listOf("a0", "a1", "b0", "a2"), order)
    }
}
