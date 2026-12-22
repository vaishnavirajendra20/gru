package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.ProviderCapabilities
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * A second, independent provider that behaves like a runtime without constrained decoding: it streams a character at a
 * time and cannot be held to a schema. It proves that features do not depend on one runtime (D-025).
 */
class UnconstrainedFakeProvider(
    var answer: (GenerationRequest) -> String = { "one two three" },
) : LanguageModelProvider {
    private var loaded: ProviderCapabilities? = null

    override fun capabilities(): ProviderCapabilities? = loaded

    override suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit> {
        loaded =
            ProviderCapabilities(config.contextLength, false, false, Accelerator.CPU, asset.languages, asset.id)
        return AppResult.Ok(Unit)
    }

    override suspend fun unload() {
        loaded = null
    }

    override fun createSession(): AppResult<ModelSession> =
        if (loaded == null) {
            AppResult.Err(AppError.ModelMissing)
        } else {
            AppResult.Ok(
                object : ModelSession {
                    override fun generate(request: GenerationRequest): Flow<GenerationEvent> =
                        flow {
                            answer(request).forEach { emit(GenerationEvent.Token(it.toString())) }
                            emit(GenerationEvent.Completed(CompletionReason.END_OF_TEXT))
                        }

                    override fun close() = Unit
                },
            )
        }

    override suspend fun countTokens(text: String): AppResult<Int> = AppResult.Ok(text.length)
}
