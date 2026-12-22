package com.gru.app.core.modelmanager

import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel
import com.gru.app.core.model.LoadConfig

/** Everything that must hold before the runtime may see the file, cheapest first (plan T2.3.3), then the load. */
internal class ModelLoading(
    private val files: ModelFiles,
    private val board: ModelBoard,
    private val runtime: AcceleratedLoader,
    private val device: DeviceMonitor,
    private val services: ModelServices,
) {
    suspend fun release() {
        runtime.unload()
        board.markUnloaded()
    }

    suspend fun bringUp(
        model: CatalogueModel,
        anyway: Boolean,
    ): AppError? {
        val id = model.asset.id
        compatibilityError(model.asset, device.profile(), anyway)?.let { return it }
        board.change(id) { it.copy(state = ModelState.Checking(0)) }
        val checkFrom = services.clock.nowMillis()
        files.checksumError(model, board.progress(id) { ModelState.Checking(it) })?.let { return it }
        board.change(id) { it.copy(state = ModelState.Loading) }
        val loadFrom = services.clock.nowMillis()
        val length = minOf(model.asset.contextLength, LOAD_CONTEXT)
        val config = LoadConfig(contextLength = length, overrideChecks = anyway)
        val error = runtime.load(model.asset, files.file(model), config)
        val times = mapOf("check_ms" to loadFrom - checkFrom, "load_ms" to services.clock.nowMillis() - loadFrom)
        services.logger.event("model_load_times", id = id, numbers = times)
        return error
    }

    private companion object {
        /** Entry devices cannot afford the model's whole window (D-021). */
        const val LOAD_CONTEXT = 2048
    }
}
