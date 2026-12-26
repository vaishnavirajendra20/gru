package com.gru.app.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

private fun JsonObject.text(name: String) = get(name)?.jsonPrimitive?.content.orEmpty()

private fun JsonObject.number(name: String) = get(name)?.jsonPrimitive?.intOrNull

private fun JsonObject.flag(name: String) = get(name)?.jsonPrimitive?.boolean == true

private fun JsonObject.list(name: String): JsonArray = get(name)?.jsonArray ?: JsonArray(emptyList())

private fun JsonObject.texts(name: String) = list(name).map { it.jsonPrimitive.content }

private fun <T> JsonObject.objects(
    name: String,
    make: (JsonObject) -> T,
) = list(name).map { make(it.jsonObject) }

private fun strings(values: Collection<String>) = JsonArray(values.map(::JsonPrimitive))

private fun <T> array(
    values: List<T>,
    write: (T) -> JsonElement,
) = buildJsonArray { values.forEach { add(write(it)) } }

private fun parsed(text: String) = Json.parseToJsonElement(text).jsonObject

/** The stored form of the assessment types. A missing field reads as its default, so old rows stay readable. */
object AssessmentJson {
    fun write(config: TestConfig): String =
        buildJsonObject {
            put(
                "sources",
                array(config.sources) { source ->
                    buildJsonObject {
                        put("documentId", source.documentId)
                        source.first?.let { put("first", it) }
                        source.last?.let { put("last", it) }
                    }
                },
            )
            put("count", config.questionCount)
            put("types", strings(config.types.map { it.name }))
            put("mode", config.mode.name)
            put("from", config.from.name)
            put("to", config.to.name)
            config.minutes?.let { put("minutes", it) }
            put("language", config.language)
            config.paperId?.let { put("paperId", it) }
            config.schemeId?.let { put("schemeId", it) }
            if (config.focus.isNotEmpty()) put("focus", strings(config.focus))
        }.toString()

    fun config(text: String): TestConfig {
        val json = parsed(text)
        return TestConfig(
            sources = json.objects("sources") { TestSource(it.text("documentId"), it.number("first"), it.number("last")) },
            questionCount = json.number("count") ?: 0,
            types = json.texts("types").map(QuestionType::valueOf).toSet(),
            mode = TestMode.valueOf(json.text("mode")),
            from = Level.valueOf(json.text("from")),
            to = Level.valueOf(json.text("to")),
            minutes = json.number("minutes"),
            language = json.text("language"),
            paperId = json["paperId"]?.jsonPrimitive?.content,
            schemeId = json["schemeId"]?.jsonPrimitive?.content,
            focus = json.texts("focus"),
        )
    }

    fun write(question: Question): String =
        buildJsonObject {
            put("id", question.id)
            put("type", question.type.name)
            put("text", question.text)
            put(
                "rubric",
                array(question.rubric.points) { point ->
                    buildJsonObject {
                        put("text", point.text)
                        put("marks", point.marks)
                        put("required", point.required)
                    }
                },
            )
            put("commonErrors", strings(question.rubric.commonErrors))
            put("answerKey", question.answerKey)
            put(
                "sources",
                array(question.sources) { source ->
                    buildJsonObject {
                        put("documentId", source.documentId)
                        put("title", source.title)
                        put("page", source.page)
                        put("quote", source.quote)
                    }
                },
            )
            put("level", question.difficulty.level.name)
            put("steps", question.difficulty.steps)
            put("prerequisites", strings(question.difficulty.prerequisites))
            put("objective", question.objective)
            put("options", strings(question.options))
            question.correct?.let { put("correct", it) }
            put("rationales", strings(question.rationales))
            put("concepts", strings(question.concepts))
            put("alternatives", strings(question.alternatives))
            put("misconceptions", strings(question.misconceptions))
            put("extension", question.extension)
        }.toString()

    fun question(text: String): Question {
        val json = parsed(text)
        val points = json.objects("rubric") { RubricPoint(it.text("text"), it.number("marks") ?: 1, it.flag("required")) }
        return Question(
            id = json.text("id"),
            type = QuestionType.valueOf(json.text("type")),
            text = json.text("text"),
            rubric = Rubric(points, json.texts("commonErrors")),
            answerKey = json.text("answerKey"),
            sources =
                json.objects("sources") {
                    QuestionSource(it.text("documentId"), it.text("title"), it.number("page") ?: 0, it.text("quote"))
                },
            difficulty = Difficulty(Level.valueOf(json.text("level")), json.number("steps") ?: 1, json.texts("prerequisites")),
            objective = json.text("objective"),
            options = json.texts("options"),
            correct = json.number("correct"),
            rationales = json.texts("rationales"),
            concepts = json.texts("concepts"),
            alternatives = json.texts("alternatives"),
            misconceptions = json.texts("misconceptions"),
            extension = json.flag("extension"),
        )
    }

    fun write(answer: TestAnswer): String =
        buildJsonObject {
            put("questionId", answer.questionId)
            put("text", answer.text)
            answer.choice?.let { put("choice", it) }
            put("millis", answer.millis)
            put("helpUsed", answer.helpUsed)
            put("revealed", answer.revealed)
        }.toString()

    fun answer(text: String): TestAnswer {
        val json = parsed(text)
        return TestAnswer(
            questionId = json.text("questionId"),
            text = json.text("text"),
            choice = json.number("choice"),
            millis = json["millis"]?.jsonPrimitive?.long ?: 0,
            helpUsed = json.flag("helpUsed"),
            revealed = json.flag("revealed"),
        )
    }

    fun write(flags: List<IntegrityFlag>): String =
        array(flags) {
            buildJsonObject {
                put("event", it.event.name)
                put("at", it.at)
            }
        }.toString()

    fun flags(text: String): List<IntegrityFlag> =
        Json.parseToJsonElement(text).jsonArray.map {
            val json = it.jsonObject
            IntegrityFlag(IntegrityEvent.valueOf(json.text("event")), json.getValue("at").jsonPrimitive.long)
        }

    fun write(evaluation: Evaluation): String =
        buildJsonObject {
            put("questionId", evaluation.questionId)
            put("marks", evaluation.marks)
            put("outOf", evaluation.outOf)
            put(
                "points",
                array(evaluation.points) { point ->
                    buildJsonObject {
                        put("point", point.point)
                        put("marks", point.marks)
                        put("outOf", point.outOf)
                        put("evidence", point.evidence)
                    }
                },
            )
            put(
                "mistakes",
                array(evaluation.mistakes) { mistake ->
                    buildJsonObject {
                        put("kind", mistake.kind.name)
                        put("note", mistake.note)
                        put("evidence", mistake.evidence)
                    }
                },
            )
            put("confidence", evaluation.confidence)
            put("needsReview", evaluation.needsReview)
            put("feedback", evaluation.feedback)
        }.toString()

    fun evaluation(text: String): Evaluation {
        val json = parsed(text)
        return Evaluation(
            questionId = json.text("questionId"),
            marks = json.getValue("marks").jsonPrimitive.int,
            outOf = json.getValue("outOf").jsonPrimitive.int,
            points =
                json.objects("points") {
                    PointResult(it.text("point"), it.number("marks") ?: 0, it.number("outOf") ?: 0, it.text("evidence"))
                },
            mistakes = json.objects("mistakes") { Mistake(MistakeKind.valueOf(it.text("kind")), it.text("note"), it.text("evidence")) },
            confidence = json.getValue("confidence").jsonPrimitive.float,
            needsReview = json.flag("needsReview"),
            feedback = json.text("feedback"),
        )
    }
}
