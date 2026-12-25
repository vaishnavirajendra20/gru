package com.gru.app.core.assessment

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Role
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val SCHEMA =
    """{"type":"object","required":["met","quote"],"properties":{"met":{"type":"boolean"},"quote":{"type":"string"}}}"""
private const val TOKENS = 100

/** Asks the local model whether an answer makes a point. The answer is the student's text, so it is fenced off. */
class ModelJudge(
    private val generator: StructuredGenerator,
) : PointJudge {
    override suspend fun judge(
        question: String,
        point: String,
        answer: String,
    ): Judgement? {
        val message = "Question: $question\nPoint: $point\nAnswer:\n${PromptGuard.block("A1", UntrustedText(answer))}"
        val spec =
            PromptSpec(
                systemPrompt = Prompts.GRADE_POINT,
                turns = listOf(ChatMessage(Role.USER, message)),
                maxTokens = TOKENS,
                preset = SamplingPreset.PRECISE,
                outputSchema = SCHEMA,
                shapeInPrompt = true,
            )
        val reply = (generator.generate(spec, maxRetries = 1) as? Structured.Ok)?.value?.jsonObject ?: return null
        val met = reply.getValue("met").jsonPrimitive.content == "true"
        return Judgement(met, reply.getValue("quote").jsonPrimitive.content)
    }
}
