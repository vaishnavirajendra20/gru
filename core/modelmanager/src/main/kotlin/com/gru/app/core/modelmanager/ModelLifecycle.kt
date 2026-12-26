package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.aiapi.ModelSession
import com.gru.app.core.common.AppResult
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.device.ThermalStatus
import com.gru.app.core.device.isHot
import com.gru.app.core.model.AppError
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.ProviderCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private class Target(
    val asset: ModelAsset,
    val file: File,
    val config: LoadConfig,
)

/**
 * The single owner of the model in memory (plan Part 2.6). Everything else talks to this as its
 * [LanguageModelProvider]. Loading, replying and unloading take one lock, so requests run one at a time and a model is
 * never closed mid-reply. A model the app unloads by itself is loaded again by the next request.
 */
@Suppress("TooManyFunctions") // the one owner of the model in memory; every way in or out has to take its lock
class ModelLifecycle(
    private val runtime: LanguageModelProvider,
    private val device: DeviceMonitor,
    private val scope: CoroutineScope,
    private val marker: LoadMarker,
    private val policy: LifecyclePolicy = LifecyclePolicy(),
) : LanguageModelProvider {
    private val lock = Mutex()
    private val mutable = MutableStateFlow(LifecycleStatus(interrupted = marker.read()))
    val status: StateFlow<LifecycleStatus> = mutable.asStateFlow()

    /** What the student asked to have loaded; cleared only by [unload] or another [load]. */
    @Volatile private var wanted: Target? = null

    @Volatile private var known: ProviderCapabilities? = null

    @Volatile private var savingPower = false

    @Volatile private var hot = false
    private var idleTimer: Job? = null

    /** Reports the wanted model as available even while it is paused. */
    override fun capabilities(): ProviderCapabilities? = if (wanted == null) null else known

    override suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit> =
        lock.withLock {
            wanted = null
            bringUp(Target(asset, file, config))
        }

    override suspend fun unload() {
        lock.withLock {
            wanted = null
            idleTimer?.cancel()
            mutable.update { it.copy(state = LifecycleState.UNLOADING) }
            runtime.unload()
            marker.clear()
            mutable.value = LifecycleStatus(interrupted = mutable.value.interrupted)
        }
    }

    /**
     * Runs [work] with another model in place of the wanted one. What was wanted is wanted again afterwards and loaded
     * by its next request. A model that does not load leaves the wanted one to do the work.
     */
    suspend fun <T> borrowing(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
        work: suspend () -> T,
    ): T {
        val (before, knownBefore) = lock.withLock { wanted to known }
        load(asset, file, config)
        if (wanted == null) giveBack(before, knownBefore)
        return try {
            work()
        } finally {
            if (wanted?.asset == asset) withContext(NonCancellable) { giveBack(before, knownBefore) }
        }
    }

    private suspend fun giveBack(
        target: Target?,
        capabilities: ProviderCapabilities?,
    ) {
        lock.withLock {
            idleTimer?.cancel()
            runtime.unload()
            marker.clear()
            wanted = target
            known = capabilities
            mutable.value = LifecycleStatus(modelId = target?.asset?.id, interrupted = mutable.value.interrupted)
        }
    }

    override fun createSession(): AppResult<ModelSession> =
        if (wanted == null) {
            AppResult.Err(AppError.ModelMissing)
        } else {
            AppResult.Ok(
                object : ModelSession {
                    override fun generate(request: GenerationRequest): Flow<GenerationEvent> = flow { reply(request) }

                    override fun close() = Unit
                },
            )
        }

    override suspend fun countTokens(text: String): AppResult<Int> = runtime.countTokens(text)

    /** Runs [work] while no model is being loaded, replying or unloaded. It must not ask this model for anything. */
    suspend fun <T> alone(work: suspend () -> T): T = lock.withLock { work() }

    /** Starts reacting to memory pressure, heat and power saving. Call once. */
    fun watch() {
        scope.launch { device.memoryPressure.collect { evict(UnloadReason.MEMORY) } }
        scope.launch {
            device.thermalStatus.collect {
                hot = isHot(it)
                if (it == ThermalStatus.CRITICAL) evict(UnloadReason.HEAT)
            }
        }
        scope.launch { device.powerSave.collect { savingPower = it } }
    }

    /** Takes the model out of memory but keeps it wanted. Waits for a reply in progress. */
    private suspend fun evict(reason: UnloadReason) {
        lock.withLock {
            if (mutable.value.state != LifecycleState.READY) return
            mutable.update { it.copy(state = LifecycleState.UNLOADING) }
            runtime.unload()
            marker.clear()
            mutable.update { it.copy(state = LifecycleState.UNLOADED, paused = reason) }
        }
    }

    private suspend fun FlowCollector<GenerationEvent>.reply(request: GenerationRequest) {
        lock.withLock {
            val target = wanted
            if (target == null) {
                emit(GenerationEvent.Failed(AppError.ModelMissing))
                return
            }
            idleTimer?.cancel()
            if (mutable.value.state != LifecycleState.READY) {
                val error =
                    compatibilityError(target.asset, device.profile(), target.config.overrideChecks)
                        ?: (bringUp(target) as? AppResult.Err)?.error
                if (error != null) {
                    mutable.update { it.copy(state = LifecycleState.FAILED, error = error) }
                    emit(GenerationEvent.Failed(error))
                    return
                }
            }
            mutable.update { it.copy(state = LifecycleState.BUSY) }
            try {
                when (val session = runtime.createSession()) {
                    is AppResult.Err -> emit(GenerationEvent.Failed(session.error))
                    is AppResult.Ok -> session.value.use { emitAll(it.generate(cooled(request))) }
                }
            } finally {
                mutable.update { it.copy(state = LifecycleState.READY) }
                restartIdleTimer()
            }
        }
    }

    /** While the device is hot a long reply is cut shorter. A constrained one is not: half of it would be no use. */
    private fun cooled(request: GenerationRequest) =
        if (hot && request.outputSchema == null && request.maxTokens > HOT_MAX_TOKENS) {
            request.copy(maxTokens = HOT_MAX_TOKENS)
        } else {
            request
        }

    /** Not cancellable: a half-finished load would leave the state and the runtime disagreeing. */
    private suspend fun bringUp(target: Target): AppResult<Unit> =
        withContext(NonCancellable) {
            val asset = target.asset
            val megabytes = (asset.sizeBytes / BYTES_PER_MB).toInt()
            mutable.value = LifecycleStatus(LifecycleState.LOADING, asset.id, estimatedRamMb = megabytes)
            marker.set(asset.id)
            val result = runtime.load(asset, target.file, target.config)
            if (result is AppResult.Err) {
                marker.clear()
                mutable.update { it.copy(state = LifecycleState.FAILED, error = result.error) }
            } else {
                wanted = target
                known = runtime.capabilities()
                mutable.update { it.copy(state = LifecycleState.READY, accelerator = known?.accelerator) }
                restartIdleTimer()
            }
            result
        }

    private fun restartIdleTimer() {
        idleTimer?.cancel()
        val battery = device.batteryPercent()
        val saving = savingPower || (battery != null && battery <= policy.lowBatteryPercent)
        idleTimer =
            scope.launch {
                delay(if (saving) policy.savingIdleMs else policy.idleMs)
                evict(UnloadReason.IDLE)
            }
    }

    private companion object {
        const val BYTES_PER_MB = 1024L * 1024

        /** DRAFT until heat is measured on devices (D-010). */
        const val HOT_MAX_TOKENS = 256
    }
}
