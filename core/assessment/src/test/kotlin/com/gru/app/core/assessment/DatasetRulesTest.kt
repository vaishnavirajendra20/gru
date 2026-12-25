package com.gru.app.core.assessment

import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestSource
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What is built from a passage with no model, on every passage of `datasets/question-generation`. */
class DatasetRulesTest {
    private val cases =
        File("../../datasets/question-generation/v1/passages.jsonl").readLines().filter(String::isNotBlank).map {
            Json.parseToJsonElement(it).jsonObject
        }

    private val rules =
        listOf(
            FormulaMcq(),
            TermMcq(),
            TrueFalse(),
            TermDefinition(),
            ReasonShort(),
            FormulaProblem(),
            Explain(),
            Compare(),
            Labelling(),
            Classmate(),
        )

    @Test
    fun everyQuestionIsKeyedFromItsPassageAndAPassageWithNothingGivesNone() =
        runTest {
            val config = TestConfig(listOf(TestSource("doc")), 4, QuestionType.entries.toSet())
            var made = 0
            cases.forEach { case ->
                val passage = case.getValue("source").jsonPrimitive.content
                val nothing = case.getValue("checks").jsonArray.any { it.jsonPrimitive.content == "no_questions" }
                val questions = QuestionWriter(rules).write(config, planEvidence(listOf(hit(passage)), 4)).questions
                if (nothing) assertEquals(passage, 0, questions.size)
                questions.forEach { question ->
                    made++
                    assertTrue(question.sources.single().quote in passage)
                    assertTrue(question.rubric.marks > 0)
                    assertEquals(question.options.size, question.options.distinct().size)
                    question.correct?.let { assertTrue(it in question.options.indices) }
                }
            }
            assertTrue("$made", made >= cases.size)
        }
}
