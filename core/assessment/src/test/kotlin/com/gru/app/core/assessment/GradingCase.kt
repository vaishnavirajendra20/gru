package com.gru.app.core.assessment

import com.gru.app.core.model.Difficulty
import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.TestAnswer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** One case of `datasets/grading`: a question, an answer and the marks written down for it beforehand. */
internal data class GradingCase(
    val id: String,
    val kind: String,
    val question: Question,
    val answer: TestAnswer,
    val expected: Int,
)

internal fun gradingCases(): List<GradingCase> =
    File("../../datasets/grading/v1/answers.jsonl").readLines().filter(String::isNotBlank).map { line ->
        val json = Json.parseToJsonElement(line).jsonObject
        val asked = json.getValue("question").jsonObject
        val rubric = json.getValue("rubric").jsonObject
        val points =
            rubric.getValue("points").jsonArray.map { it.jsonObject }.map {
                RubricPoint(
                    it.getValue("text").jsonPrimitive.content,
                    it.getValue("marks").jsonPrimitive.int,
                    it.getValue("required").jsonPrimitive.boolean,
                )
            }
        val question =
            Question(
                "q",
                QuestionType.valueOf(asked.getValue("type").jsonPrimitive.content),
                asked.getValue("text").jsonPrimitive.content,
                Rubric(points, rubric.getValue("commonErrors").jsonArray.map { it.jsonPrimitive.content }),
                points.joinToString("\n") { it.text },
                emptyList(),
                Difficulty(Level.UNDERSTANDING),
            )
        GradingCase(
            json.getValue("id").jsonPrimitive.content,
            json.getValue("kind").jsonPrimitive.content,
            question,
            TestAnswer("q", json.getValue("studentAnswer").jsonPrimitive.content),
            json.getValue("humanMarks").jsonPrimitive.int,
        )
    }
