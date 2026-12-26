package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.Level
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.Observation
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.StrategyOutcome
import com.gru.app.core.model.StudyConcept
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PersonaliseTest {
    private val concepts = listOf("force", "mole", "atom").map { StudyConcept(it, it) }

    private fun JsonObject.value(name: String) = get(name)?.takeIf { it != JsonNull }?.jsonPrimitive

    private fun got(case: JsonObject): Personal {
        val evidence =
            case.getValue("history").jsonArray.map { it.jsonObject }.mapIndexed { i, row ->
                val share = row.getValue("share").jsonPrimitive.float
                Evidence(
                    row.value("topic")!!.content,
                    EvidenceSource.TEST,
                    "$i",
                    i + 1L,
                    questionType = row.value("type")?.content?.let(QuestionType::valueOf) ?: QuestionType.SHORT,
                    level = row.value("level")?.content?.let(Level::valueOf) ?: Level.RECALL,
                    share = share,
                    mistakes = if (share == 0f) setOf(MistakeKind.WRONG_CLAIM) else emptySet(),
                )
            }
        val outcomes =
            List(case.getValue("askedSimpler").jsonPrimitive.int) {
                StrategyOutcome("s", Observation.ASKED_SIMPLER, "d", it.toLong())
            }
        val topics = Profile.topics(concepts, evidence, 100)
        return personalise(case.value("question")!!.content, "d", topics, mistakeHistory(concepts, evidence), outcomes)
    }

    /** Each change must be the expected one, unrelated history must change nothing, and every change says why. */
    @Test
    fun `the personalisation set is met`() {
        val failed =
            File("../../datasets/personalization/v1/cases.jsonl")
                .readLines()
                .map { Json.parseToJsonElement(it).jsonObject }
                .mapNotNull { case ->
                    val made = got(case)
                    val level = case.value("level")?.content
                    val checks = case.getValue("checksStep").jsonPrimitive.boolean
                    val explained = made.because.isEmpty() == (made.level == null && !made.repeatedError)
                    val right = made.level?.name == level && made.repeatedError == checks && explained
                    "${case.value("id")!!.content} $made".takeUnless { right }
                }
        assertEquals(emptyList<String>(), failed)
    }
}
