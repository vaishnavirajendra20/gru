package com.gru.app.core.reliability

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.SamplingParams

/** Named sampling settings, so features do not pick numbers of their own. */
enum class SamplingPreset(
    val params: SamplingParams,
) {
    /** The most likely token every time: grading, extraction, structured output. */
    PRECISE(SamplingParams(temperature = 0.0)),
    BALANCED(SamplingParams(temperature = 0.7)),

    /** More variety, for example new practice questions. */
    VARIED(SamplingParams(temperature = 1.0)),
}

/** One request from a feature. [turns] ends with the student's (or app's) message. */
data class PromptSpec(
    val systemPrompt: PromptRef,
    val turns: List<ChatMessage>,
    val maxTokens: Int,
    val preset: SamplingPreset = SamplingPreset.BALANCED,
    val stopSequences: List<String> = emptyList(),
    val outputSchema: String? = null,
    /**
     * The system prompt already shows the shape of the reply: do not constrain the output or add the schema to the
     * prompt. The reply is still validated against [outputSchema].
     */
    val shapeInPrompt: Boolean = false,
    /** See [com.gru.app.core.model.GenerationRequest.preferDevice]. */
    val preferDevice: Boolean = false,
)
