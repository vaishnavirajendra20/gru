package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.ProviderCapabilities
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * A runtime that can run one language model at a time. Implementations live in `ai/`; no runtime type crosses this
 * boundary. The other providers of `docs/architecture/INTERFACES.md` are added with the parts that implement them.
 */
interface LanguageModelProvider {
    /** Null while no model is loaded. */
    fun capabilities(): ProviderCapabilities?

    /** [file] must already have passed checksum and compatibility checks. */
    suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit>

    suspend fun unload()

    fun createSession(): AppResult<ModelSession>

    /** May be an estimate that errs high, when the runtime has no tokenizer call. */
    suspend fun countTokens(text: String): AppResult<Int>
}

interface ModelSession : AutoCloseable {
    /** Ends with [GenerationEvent.Completed] or [GenerationEvent.Failed]. Cancel by cancelling the collector. */
    fun generate(request: GenerationRequest): Flow<GenerationEvent>
}
