package com.gru.app.core.assessment

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Role
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptRef
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A question answered in words. Its key is its rubric points, each of which the passage states. */
internal fun written(
    slot: Slot,
    type: QuestionType,
    text: String,
    points: List<RubricPoint>,
    quote: String,
): Question =
    Question(
        id = "",
        type = type,
        text = text,
        rubric = Rubric(points),
        answerKey = points.joinToString("\n") { it.text },
        sources = listOf(sourceOf(slot.evidence, quote)),
        difficulty = difficulty(slot.level),
        concepts = points.flatMap { contentWords(it.text) }.distinct(),
    )

private const val OPEN_SCHEMA =
    """{"type":"object","required":["question","points"],"properties":{
    "question":{"type":"string"},"points":{"type":"array","items":{"type":"string"}}}}"""
private const val OPEN_TOKENS = 320

/** A point must be this much the passage's own words, so that nothing the material does not say is asked for. */
private const val GROUNDED = 0.6
private const val MOST_POINTS = 6
private const val SHORTEST_QUESTION = 10
private const val GIVEN_AWAY = 0.8

/** What is wrong with a written question and its points; empty when nothing is. */
fun openProblems(
    question: String,
    points: List<String>,
    passage: String,
): List<String> =
    buildList {
        if (question.length < SHORTEST_QUESTION) add("ask a whole question")
        if (points.size !in 1..MOST_POINTS) add("give one to six points")
        if (points.any { support(it, passage) < GROUNDED }) add("a point is not in the material")
        if (points.any { support(it, question) >= GIVEN_AWAY }) add("the question gives a point away")
    }

/** The local model writes the question and its points; kept only when every point is in the passage (T7.3.2). */
class ModelOpen(
    private val generator: StructuredGenerator,
    override val type: QuestionType,
    private val wanted: String,
    private val prompt: PromptRef = Prompts.QUESTION_OPEN,
) : QuestionMaker {
    override suspend fun make(slot: Slot): Question? {
        val source = PromptGuard.block("S1", UntrustedText(slot.text))
        val spec =
            PromptSpec(
                systemPrompt = prompt,
                turns = listOf(ChatMessage(Role.USER, "$source\n\nKind: $wanted.")),
                maxTokens = OPEN_TOKENS,
                preset = SamplingPreset.PRECISE,
                outputSchema = OPEN_SCHEMA,
                shapeInPrompt = true,
            )
        val reply = (generator.generate(spec, maxRetries = 1) as? Structured.Ok)?.value?.jsonObject ?: return null
        val text =
            reply
                .getValue("question")
                .jsonPrimitive.content
                .trim()
        val points =
            reply
                .getValue("points")
                .jsonArray
                .map { it.jsonPrimitive.content.trim() }
                .distinct()
        if (openProblems(text, points, slot.text).isNotEmpty()) return null
        return written(slot, type, text, points.map { RubricPoint(it) }, quoteFor(points.first(), slot.text))
    }
}
