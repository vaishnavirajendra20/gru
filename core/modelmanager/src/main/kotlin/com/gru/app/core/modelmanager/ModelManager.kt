package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.InputStream

/** Small services the manager needs, grouped to keep its constructor readable. */
class ModelServices(
    val dispatchers: DispatcherProvider,
    val clock: Clock,
    val logger: ContentFreeLogger,
)

/**
 * Takes a catalogue model from a file the student picked to a loaded runtime (plan Part 2.3). Actions run one at a
 * time in [scope], which outlives any screen, so leaving a screen does not stop a copy.
 */
class ModelManager(
    catalogue: List<CatalogueModel>,
    store: FileStore,
    private val provider: LanguageModelProvider,
    private val device: DeviceMonitor,
    private val scope: CoroutineScope,
    private val services: ModelServices,
) {
    private val lock = Mutex()
    private val files = ModelFiles(store)
    private val board = ModelBoard(catalogue, services.logger)
    private var importJob: Job? = null

    val models: StateFlow<List<ModelStatus>> = board.models

    /** Reads what is on disk. The checksum is left to [load], which needs it anyway. */
    fun refresh(): Job =
        action {
            models.value.forEach { status ->
                val onDisk = if (files.file(status.model).isFile) ModelState.Installed else ModelState.NotInstalled
                board.change(status.model.asset.id) {
                    it.copy(
                        state = if (it.state == ModelState.Loaded) it.state else onDisk,
                        licenceAccepted = files.isAccepted(it.model),
                    )
                }
            }
        }

    fun acceptLicence(id: String): Job =
        action {
            val error = files.accept(board.status(id).model, services.clock.nowMillis())
            if (error != null) board.fail(id, error) else board.change(id) { it.copy(licenceAccepted = true, error = null) }
        }

    /** [open] gives the file the student picked, from any storage, or null when it cannot be read. */
    fun import(
        id: String,
        open: () -> InputStream?,
    ): Job {
        val job =
            action {
                val status = board.status(id)
                when {
                    !files.isAccepted(status.model) -> board.fail(id, AppError.LicenceNotAccepted)
                    status.state != ModelState.Loaded -> copyIn(status, open)
                }
            }
        importJob = job
        return job
    }

    /** Stops a running import; the partial copy is deleted. */
    fun cancelImport() {
        importJob?.cancel()
    }

    fun load(id: String): Job =
        action {
            val model = board.status(id).model
            board.change(id) { it.copy(error = null) }
            val error = bringUp(model)
            if (error == null) {
                board.change(id) { it.copy(state = ModelState.Loaded) }
                services.logger.event("model_loaded", id = id)
            } else {
                val left = if (files.file(model).isFile) ModelState.Installed else ModelState.NotInstalled
                board.change(id) { it.copy(state = left) }
                board.fail(id, error)
            }
        }

    fun unload(): Job = action { release() }

    fun remove(id: String): Job =
        action {
            val status = board.status(id)
            if (status.state == ModelState.Loaded) release()
            files.delete(status.model)
            board.change(id) { it.copy(state = ModelState.NotInstalled, error = null) }
        }

    private suspend fun copyIn(
        before: ModelStatus,
        open: () -> InputStream?,
    ) {
        val id = before.model.asset.id
        board.change(id) { it.copy(state = ModelState.Importing(0), error = null) }
        val job = currentCoroutineContext()
        val progress = board.progress(id) { ModelState.Importing(it) }
        var after = before.state
        try {
            val error =
                files.copy(before.model, open) {
                    job.ensureActive()
                    progress(it)
                }
            if (error == null) {
                after = ModelState.Installed
                services.logger.event("model_imported", id = id)
            } else {
                board.fail(id, error)
            }
        } finally {
            // Also reached when the copy is cancelled.
            board.change(id) { it.copy(state = after) }
        }
    }

    /** Everything that must hold before the runtime may see the file, cheapest first (plan T2.3.3), then the load. */
    private suspend fun bringUp(model: CatalogueModel): AppError? {
        val id = model.asset.id
        files.quickError(model)?.let { return it }
        // A model already in memory must go first, or its memory counts against the next one.
        release()
        compatibilityError(model.asset, device.profile())?.let { return it }
        board.change(id) { it.copy(state = ModelState.Checking(0)) }
        val checkFrom = services.clock.nowMillis()
        files.checksumError(model, board.progress(id) { ModelState.Checking(it) })?.let { return it }
        board.change(id) { it.copy(state = ModelState.Loading) }
        val loadFrom = services.clock.nowMillis()
        val config = LoadConfig(contextLength = minOf(model.asset.contextLength, LOAD_CONTEXT))
        val error = (provider.load(model.asset, files.file(model), config) as? AppResult.Err)?.error
        val times = mapOf("check_ms" to loadFrom - checkFrom, "load_ms" to services.clock.nowMillis() - loadFrom)
        services.logger.event("model_load_times", id = id, numbers = times)
        return error
    }

    private suspend fun release() {
        provider.unload()
        board.markUnloaded()
    }

    private fun action(block: suspend () -> Unit): Job = scope.launch(services.dispatchers.io) { lock.withLock { block() } }

    private companion object {
        /** Entry devices cannot afford the model's whole window (D-021). */
        const val LOAD_CONTEXT = 2048
    }
}
