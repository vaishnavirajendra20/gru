package com.gru.app.core.teaching

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Role
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.verification.MathExtractor
import com.gru.app.core.verification.ToolRequest
import com.gru.app.core.verification.isMaths
import com.gru.app.core.verification.toolRequest

private const val SCHEMA =
    """{"type":"object","required":["tool"],"properties":{"tool":{"type":"string"},"expression":{"type":"string"},""" +
        """"equation":{"type":"string"}}}"""
private const val MAX_TOKENS = 60
private val NUMBER = Regex("""\d+(?:\.\d+)?""")

/**
 * A calculation a question asks for. [fromWords] is true when the application read it out of the question itself;
 * false when the model put it into maths, which is then not checked and must be shown to the student as its reading.
 */
data class Planned(
    val request: ToolRequest,
    val fromWords: Boolean,
)

/**
 * Decides which calculation to run for a question (plan T6.3.3). Rules first; the model only for a question with a
 * number in it that the rules could not read. Only the student's words are given to it, never a document's
 * (plan T6.3.4), and it may only use numbers that are in them.
 */
class MathPlanner(
    private val generator: StructuredGenerator? = null,
) {
    suspend fun plan(question: String): Planned? {
        MathExtractor.find(question)?.let { return Planned(it, fromWords = true) }
        if (generator == null || question.none(Char::isDigit)) return null
        return fromModel(question)?.let { Planned(it, fromWords = false) }
    }

    private suspend fun fromModel(question: String): ToolRequest? {
        val spec =
            PromptSpec(
                systemPrompt = Prompts.TOOL,
                turns = listOf(ChatMessage(Role.USER, "Question: $question")),
                maxTokens = MAX_TOKENS,
                preset = SamplingPreset.PRECISE,
                outputSchema = SCHEMA,
                shapeInPrompt = true,
            )
        val reply = generator?.generate(spec) as? Structured.Ok ?: return null
        val request = toolRequest(reply.value) ?: return null
        val given = NUMBER.findAll(question).map { it.value }.toSet()
        val written = request.args.values.joinToString(" ")
        // A square may be written ^2 and a half ^0.5 without the question holding the figure.
        val used = NUMBER.findAll(written.replace(Regex("""\^\s*[\d.]+"""), "")).map { it.value }
        return request.takeIf { used.all { it in given } && request.args.values.all(::isMaths) }
    }
}
