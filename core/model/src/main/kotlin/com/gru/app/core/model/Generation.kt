package com.gru.app.core.model

enum class Role { SYSTEM, USER, ASSISTANT }

data class ChatMessage(
    val role: Role,
    val text: String,
)

data class SamplingParams(
    val temperature: Double = 0.7,
    val topK: Int = 40,
    val topP: Double = 0.95,
    val seed: Int? = null,
)

/** [outputSchema] is a JSON schema; providers without constrained decoding leave validation to the caller. */
data class GenerationRequest(
    val messages: List<ChatMessage>,
    val maxTokens: Int,
    val sampling: SamplingParams = SamplingParams(),
    val stopSequences: List<String> = emptyList(),
    val outputSchema: String? = null,
    /** Answer on this device when a local model is there, even if a cloud model is switched on. */
    val preferDevice: Boolean = false,
)

enum class CompletionReason { END_OF_TEXT, STOP_SEQUENCE, MAX_TOKENS }

sealed interface GenerationEvent {
    /**
     * Sent before the first token when a cloud model is switched on. [cloud] names the company that is answering;
     * null means the local model is answering in its place.
     */
    data class AnsweredBy(
        val cloud: String?,
    ) : GenerationEvent

    data class Token(
        val text: String,
    ) : GenerationEvent

    data class Metrics(
        val promptTokens: Int,
        val outputTokens: Int,
        val firstTokenMs: Long,
        val totalMs: Long,
    ) : GenerationEvent

    data class Completed(
        val reason: CompletionReason,
    ) : GenerationEvent

    data class Failed(
        val error: AppError,
    ) : GenerationEvent
}

data class ProviderCapabilities(
    val contextLength: Int,
    val supportsConstrainedDecoding: Boolean,
    val supportsTools: Boolean,
    val accelerator: Accelerator,
    val languages: Set<String>,
    val modelId: String = "",
)

data class LoadConfig(
    val accelerator: Accelerator = Accelerator.CPU,
    val contextLength: Int,
    val threads: Int? = null,
    /** The student chose to load despite a memory warning. */
    val overrideChecks: Boolean = false,
)
