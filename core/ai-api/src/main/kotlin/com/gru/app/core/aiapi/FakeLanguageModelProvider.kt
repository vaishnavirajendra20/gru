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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * Deterministic provider for tests of everything above the runtime. [reply] scripts the answer to each request; set
 * [failLoad] or [failGeneration] to exercise error paths.
 */
class FakeLanguageModelProvider(
    var reply: (GenerationRequest) -> List<String> = { listOf("ok") },
    var failLoad: AppError? = null,
    var failGeneration: AppError? = null,
) : LanguageModelProvider {
    private var loaded: ProviderCapabilities? = null

    val requests = mutableListOf<GenerationRequest>()

    /** Sessions created and not yet closed. */
    var openSessions = 0
        private set

    /** Pause before each token, to test cancelling mid-reply. */
    var tokenDelayMs = 0L

    override fun capabilities(): ProviderCapabilities? = loaded

    override suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit> {
        failLoad?.let { return AppResult.Err(it) }
        loaded =
            ProviderCapabilities(config.contextLength, true, false, Accelerator.CPU, asset.languages, asset.id)
        return AppResult.Ok(Unit)
    }

    override suspend fun unload() {
        loaded = null
    }

    override fun createSession(): AppResult<ModelSession> =
        if (loaded == null) AppResult.Err(AppError.ModelMissing) else AppResult.Ok(Session().also { openSessions++ })

    override suspend fun countTokens(text: String): AppResult<Int> = AppResult.Ok(text.split(' ').count { it.isNotEmpty() })

    private inner class Session : ModelSession {
        override fun generate(request: GenerationRequest): Flow<GenerationEvent> =
            flow {
                requests += request
                val error = failGeneration
                if (error != null) {
                    emit(GenerationEvent.Failed(error))
                } else {
                    reply(request).forEach {
                        delay(tokenDelayMs)
                        emit(GenerationEvent.Token(it))
                    }
                    emit(GenerationEvent.Completed(CompletionReason.END_OF_TEXT))
                }
            }

        override fun close() {
            openSessions--
        }
    }
}
