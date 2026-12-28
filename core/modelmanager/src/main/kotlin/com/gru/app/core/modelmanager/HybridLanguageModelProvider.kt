package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.CloudClient
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.aiapi.ModelSession
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.ProviderCapabilities
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * The local model, with a cloud model in front of it when the user has switched one on. Without that, every call goes
 * straight to [local]. With it, a request that the cloud cannot answer (no network, key refused, limit reached) is
 * answered by the local model instead, and says so.
 */
class HybridLanguageModelProvider(
    private val local: LanguageModelProvider,
    private val client: CloudClient,
    private val access: CloudAccess,
    private val online: () -> Boolean,
    /** Loads the installed local model, if there is one, so that there is something to fall back on. */
    private val wake: suspend () -> Unit = {},
) : LanguageModelProvider {
    /**
     * With the cloud on, prompts are still sized for the local model, so that any of them can be handed to it. Its
     * constrained decoding is not claimed, so that the request reads the same to both.
     */
    override fun capabilities(): ProviderCapabilities? {
        val here = local.capabilities()
        val cloud = access.active() ?: return here
        if (here != null && !online()) return here
        return ProviderCapabilities(
            contextLength = here?.contextLength ?: CONTEXT_WITHOUT_LOCAL,
            supportsConstrainedDecoding = false,
            supportsTools = false,
            accelerator = here?.accelerator ?: Accelerator.CPU,
            languages = here?.languages ?: setOf("en"),
            modelId = "cloud:${cloud.model}",
        )
    }

    override suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit> = local.load(asset, file, config)

    override suspend fun unload() = local.unload()

    override fun createSession(): AppResult<ModelSession> =
        if (access.active() == null) {
            local.createSession()
        } else {
            AppResult.Ok(
                object : ModelSession {
                    override fun generate(request: GenerationRequest): Flow<GenerationEvent> = flow { route(request) }

                    override fun close() = Unit
                },
            )
        }

    /** The same estimate as the local runtime, errs high, and works with no local model. */
    override suspend fun countTokens(text: String): AppResult<Int> =
        if (access.active() == null) {
            local.countTokens(text)
        } else {
            AppResult.Ok((text.length + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN)
        }

    private suspend fun FlowCollector<GenerationEvent>.route(request: GenerationRequest) {
        // Read again: it may have been switched off since the session was made.
        val cloud = access.active()
        val hasLocal = local.capabilities() != null
        if (cloud == null || (request.preferDevice && hasLocal)) {
            onDevice(request)
            return
        }
        val failure = if (online()) ask(cloud, request) else AppError.CloudUnavailable
        if (failure == null) return
        access.report(failure)
        // After a restart nothing is loaded until it is asked for.
        if (!hasLocal) wake()
        if (local.capabilities() != null) {
            emit(GenerationEvent.AnsweredBy(null))
            onDevice(request)
        } else {
            emit(GenerationEvent.Failed(failure))
        }
    }

    /**
     * Passes the cloud's reply on. Returns why it failed before the first token, for the local model to take over.
     * After that, two half answers would be
     * worse than one, so the failure is passed on and the user can try again.
     */
    private suspend fun FlowCollector<GenerationEvent>.ask(
        cloud: CloudConfig,
        request: GenerationRequest,
    ): AppError? {
        var started = false
        var finished = false
        var failure: AppError? = null
        client.generate(cloud, request).collect { event ->
            when (event) {
                is GenerationEvent.Token -> {
                    if (!started) emit(GenerationEvent.AnsweredBy(cloud.provider.label))
                    started = true
                    emit(event)
                }

                is GenerationEvent.Failed -> {
                    if (started) {
                        access.report(event.error)
                        emit(event)
                    } else {
                        failure = event.error
                    }
                    finished = true
                }

                is GenerationEvent.Completed -> {
                    // An empty reply, such as a refusal, counts as no reply.
                    if (started) {
                        access.report(null)
                        emit(event)
                    }
                    finished = started
                }

                else -> {
                    emit(event)
                }
            }
        }
        if (finished) return failure
        if (!started) return AppError.CloudUnavailable
        emit(GenerationEvent.Failed(AppError.CloudUnavailable))
        return null
    }

    private suspend fun FlowCollector<GenerationEvent>.onDevice(request: GenerationRequest) {
        when (val session = local.createSession()) {
            is AppResult.Err -> emit(GenerationEvent.Failed(session.error))
            is AppResult.Ok -> session.value.use { it.generate(request).collect { event -> emit(event) } }
        }
    }

    private companion object {
        const val CONTEXT_WITHOUT_LOCAL = 2048
        const val CHARS_PER_TOKEN = 3
    }
}
