package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.CloudClient
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.Role
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update

/** Where the key is kept. [read] is called often and must be cheap. */
interface CloudStore {
    fun read(): CloudConfig?

    /** False when the key could not be stored safely; nothing is kept then. */
    fun write(config: CloudConfig): Boolean

    fun clear()
}

/** What the screens may know: never the key. [problem] is why the last cloud request failed. */
data class CloudState(
    val provider: CloudProvider? = null,
    val model: String = "",
    val enabled: Boolean = false,
    val problem: AppError? = null,
) {
    val saved get() = provider != null
}

/** The one place a cloud key is added, switched and removed. */
class CloudAccess(
    private val store: CloudStore,
    private val client: CloudClient,
) {
    private val mutable = MutableStateFlow(stateOf(store.read()))
    val state: StateFlow<CloudState> = mutable.asStateFlow()

    /** Null while there is no key or it is switched off: nothing may be sent then. */
    fun active(): CloudConfig? = store.read()?.takeIf { it.enabled }

    suspend fun models(
        provider: CloudProvider,
        key: String,
    ): AppResult<List<String>> = client.models(provider, key.trim())

    /** Saved and switched on only after the key and the model have answered a test request. */
    suspend fun connect(
        provider: CloudProvider,
        key: String,
        model: String,
    ): AppResult<Unit> {
        val config = CloudConfig(provider, model.trim(), key.trim())
        val test = GenerationRequest(listOf(ChatMessage(Role.USER, TEST_QUESTION)), maxTokens = TEST_TOKENS)
        val last = client.generate(config, test).toList().lastOrNull()
        return when {
            last is GenerationEvent.Failed -> {
                AppResult.Err(last.error)
            }

            last !is GenerationEvent.Completed -> {
                AppResult.Err(AppError.CloudUnavailable)
            }

            !store.write(config) -> {
                AppResult.Err(AppError.Unknown)
            }

            else -> {
                mutable.value = stateOf(config)
                AppResult.Ok(Unit)
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        val config = store.read()?.copy(enabled = enabled) ?: return
        if (store.write(config)) mutable.value = stateOf(config)
    }

    fun remove() {
        store.clear()
        mutable.value = CloudState()
    }

    internal fun report(problem: AppError?) = mutable.update { it.copy(problem = problem) }

    private fun stateOf(config: CloudConfig?) =
        if (config == null) CloudState() else CloudState(config.provider, config.model, config.enabled)

    private companion object {
        const val TEST_QUESTION = "Reply with the word OK."
        const val TEST_TOKENS = 16
    }
}
