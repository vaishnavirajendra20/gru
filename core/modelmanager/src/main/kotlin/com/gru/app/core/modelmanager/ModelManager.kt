package com.gru.app.core.modelmanager

import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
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
@Suppress("TooManyFunctions") // one function per thing the model screen can ask for
class ModelManager(
    catalogue: List<CatalogueModel>,
    store: FileStore,
    private val runtime: AcceleratedLoader,
    private val device: DeviceMonitor,
    private val scope: CoroutineScope,
    private val services: ModelServices,
) {
    private val lock = Mutex()
    private val files = ModelFiles(store)
    private val versions = InstalledVersions(store, files)
    private val board = ModelBoard(catalogue, services.logger)
    private val loading = ModelLoading(files, board, runtime, device, services)
    private val importJobs = mutableListOf<Job>()

    val models: StateFlow<List<ModelStatus>> = board.models

    /** Reads what is on disk and how each model suits the device. The checksum is left to [load]. */
    fun refresh(): Job =
        action {
            val profile = device.profile()
            val fits = models.value.associate { it.model.asset.id to fitOf(it.model.asset, profile) }
            val best =
                models.value
                    .filter { it.model.asset.purpose == ModelPurpose.LANGUAGE }
                    .filter { fits[it.model.asset.id] == Fit.GOOD || fits[it.model.asset.id] == Fit.LOW_MEMORY_NOW }
                    .maxByOrNull { it.model.asset.sizeBytes }
            models.value.forEach { status ->
                val id = status.model.asset.id
                board.change(id) {
                    versions.describe(it).copy(fit = fits.getValue(id), recommended = id == best?.model?.asset?.id)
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
        synchronized(importJobs) {
            importJobs.removeAll { it.isCompleted }
            importJobs.add(job)
        }
        return job
    }

    /** Stops every import still running; the partial copies are deleted. */
    fun cancelImport() {
        synchronized(importJobs) { importJobs.forEach(Job::cancel) }
    }

    /** [anyway] overrides a memory warning, never an unsupported device. */
    fun load(
        id: String,
        anyway: Boolean = false,
    ): Job =
        action {
            val model = board.status(id).active
            // A search model is never loaded into the language runtime.
            if (model.asset.purpose != ModelPurpose.LANGUAGE) return@action
            board.change(id) { it.copy(error = null) }
            // A model already in memory must go first, or its memory counts against the next one.
            val error = files.quickError(model) ?: loading.release().let { loading.bringUp(model, anyway) }
            if (error == null) {
                board.change(id) { it.copy(state = ModelState.Loaded) }
                services.logger.event("model_loaded", id = id)
            } else {
                val left = if (files.file(model).isFile) ModelState.Installed else ModelState.NotInstalled
                board.change(id) { it.copy(state = left) }
                board.fail(id, error)
            }
        }

    /** The file of the version in use, or null when the model is not installed. Reads the disk each time. */
    fun installedFile(id: String): File? {
        val model = versions.describe(board.status(id)).active
        return files.file(model).takeIf { files.quickError(model) == null }
    }

    fun unload(): Job = action { loading.release() }

    fun remove(id: String): Job =
        action {
            val status = board.status(id)
            if (status.state == ModelState.Loaded) loading.release()
            files.delete(status.active)
            versions.prefer(status.model, null)
            board.change(id) { versions.describe(it.copy(state = ModelState.Installed, error = null)) }
        }

    /** Deletes the version that is not in use. */
    fun removeOther(id: String): Job =
        action {
            board.status(id).other?.let(files::delete)
            board.change(id) { versions.describe(it) }
        }

    /** Switches to the other installed version, for example back from a bad update. */
    fun switchVersion(id: String): Job =
        action {
            val status = board.status(id)
            val other = status.other ?: return@action
            if (status.state == ModelState.Loaded) loading.release()
            versions.prefer(status.model, other.asset.version)
            board.change(id) { versions.describe(it.copy(error = null)) }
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
                versions.prefer(before.model, null)
                services.logger.event("model_imported", id = id)
            } else {
                board.fail(id, error)
            }
        } finally {
            // Also reached when the copy is cancelled.
            board.change(id) { versions.describe(it.copy(state = after)) }
        }
    }

    private fun action(block: suspend () -> Unit): Job = scope.launch(services.dispatchers.io) { lock.withLock { block() } }
}
