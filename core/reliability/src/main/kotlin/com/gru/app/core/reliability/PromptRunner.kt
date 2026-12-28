package com.gru.app.core.reliability

import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.ProviderCapabilities
import com.gru.app.core.model.Role
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * The way features ask a model for text (plan Part 2.4). The flow is cold and ends with [GenerationEvent.Completed] or
 * [GenerationEvent.Failed]; cancelling the collector stops the model.
 */
class PromptRunner(
    private val provider: LanguageModelProvider,
) {
    /** For counting reliability per model; null while nothing is loaded. */
    fun modelId(): String? = provider.capabilities()?.modelId

    fun run(spec: PromptSpec): Flow<GenerationEvent> =
        flow {
            val capabilities = provider.capabilities()
            if (capabilities == null) {
                emit(GenerationEvent.Failed(AppError.ModelMissing))
                return@flow
            }
            val request = requestFor(spec, capabilities)
            if (tokensIn(request) + request.maxTokens > capabilities.contextLength) {
                emit(GenerationEvent.Failed(AppError.PromptTooLong))
                return@flow
            }
            when (val session = provider.createSession()) {
                is AppResult.Err -> emit(GenerationEvent.Failed(session.error))
                is AppResult.Ok -> session.value.use { emitAll(it.generate(request)) }
            }
        }

    /** A runtime that cannot constrain its output is told the schema in words; the caller still has to validate. */
    private fun requestFor(
        spec: PromptSpec,
        capabilities: ProviderCapabilities,
    ): GenerationRequest {
        val schema = spec.outputSchema?.takeUnless { spec.shapeInPrompt }
        val constrained = capabilities.supportsConstrainedDecoding
        val instruction =
            schema
                ?.takeUnless { constrained }
                ?.let { "\n" + Prompts.text(Prompts.JSON_ONLY).replace("{schema}", it) }
                .orEmpty()
        return GenerationRequest(
            messages = listOf(ChatMessage(Role.SYSTEM, Prompts.text(spec.systemPrompt) + instruction)) + spec.turns,
            maxTokens = spec.maxTokens,
            sampling = spec.preset.params,
            stopSequences = spec.stopSequences,
            outputSchema = schema.takeIf { constrained },
            preferDevice = spec.preferDevice,
        )
    }

    /** A failed count is treated as "does not fit", so nothing overflows unnoticed. */
    private suspend fun tokensIn(request: GenerationRequest): Int =
        request.messages.fold(0) { total, message ->
            val count = (provider.countTokens(message.text) as? AppResult.Ok)?.value ?: OVER_BUDGET
            total + count + TOKENS_PER_TURN
        }

    private companion object {
        /** Room for the role markers the chat template adds. */
        const val TOKENS_PER_TURN = 8
        const val OVER_BUDGET = 1_000_000
    }
}
