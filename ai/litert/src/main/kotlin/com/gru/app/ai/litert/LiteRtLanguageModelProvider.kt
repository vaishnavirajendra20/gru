package com.gru.app.ai.litert

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.aiapi.ModelSession
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.ProviderCapabilities
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * LiteRT-LM behind [LanguageModelProvider] (D-015, D-020). One model is loaded at a time and one reply is generated at
 * a time: loading, unloading and generating all take the same lock, so a model is never closed mid-reply.
 */
class LiteRtLanguageModelProvider(
    private val cacheDir: File,
    private val dispatchers: DispatcherProvider,
) : LanguageModelProvider {
    private val lock = Mutex()

    @Volatile private var engine: Engine? = null

    @Volatile private var loaded: ProviderCapabilities? = null

    override fun capabilities(): ProviderCapabilities? = loaded

    @OptIn(ExperimentalApi::class)
    @Suppress("TooGenericExceptionCaught") // native code: every failure must become a typed error
    override suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit> =
        lock.withLock {
            withContext(dispatchers.io) {
                close()
                if (!file.isFile) return@withContext AppResult.Err(AppError.ModelMissing)
                // Without benchmark data the runtime does not say how many tokens a reply took.
                ExperimentalFlags.enableBenchmark = true
                var candidate: Engine? = null
                try {
                    candidate = Engine(engineConfig(file, config))
                    candidate.initialize()
                    engine = candidate
                    loaded = capabilitiesFor(asset, config)
                    AppResult.Ok(Unit)
                } catch (failure: Throwable) {
                    candidate?.takeIf { it.isInitialized() }?.close()
                    AppResult.Err(errorFor(failure, whileLoading = true))
                }
            }
        }

    override suspend fun unload() {
        lock.withLock { withContext(dispatchers.io) { close() } }
    }

    override fun createSession(): AppResult<ModelSession> =
        if (engine == null) AppResult.Err(AppError.ModelMissing) else AppResult.Ok(Session())

    /** The runtime has no tokenizer call; three characters a token errs high for English text. */
    override suspend fun countTokens(text: String): AppResult<Int> = AppResult.Ok((text.length + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN)

    private fun close() {
        loaded = null
        engine?.close()
        engine = null
    }

    private fun engineConfig(
        file: File,
        config: LoadConfig,
    ) = EngineConfig(
        modelPath = file.path,
        backend =
            when (config.accelerator) {
                Accelerator.CPU -> Backend.CPU(config.threads)
                Accelerator.GPU -> Backend.GPU()
                Accelerator.NPU -> Backend.NPU()
            },
        maxNumTokens = config.contextLength,
        cacheDir = cacheDir.path,
    )

    private fun capabilitiesFor(
        asset: ModelAsset,
        config: LoadConfig,
    ) = ProviderCapabilities(
        contextLength = config.contextLength,
        // The runtime accepts a schema, but the only catalogue model then fills fields with punctuation (D-032).
        supportsConstrainedDecoding = false,
        supportsTools = false,
        accelerator = config.accelerator,
        languages = asset.languages,
        modelId = asset.id,
    )

    private inner class Session : ModelSession {
        @Volatile private var closed = false

        override fun generate(request: GenerationRequest): Flow<GenerationEvent> =
            flow {
                lock.withLock {
                    val current = engine
                    if (current == null || closed) {
                        emit(GenerationEvent.Failed(AppError.ModelMissing))
                    } else {
                        emitAll(reply(current, request))
                    }
                }
            }.flowOn(dispatchers.io)

        override fun close() {
            closed = true
        }
    }

    companion object {
        /** Keep in step with the dependency; a change makes the app measure accelerators again. */
        const val RUNTIME = "litertlm-0.21.0"

        private const val CHARS_PER_TOKEN = 3
    }
}
