package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.Role
import com.gru.app.core.model.SamplingParams
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.flow.toList
import java.io.File

/**
 * Loads a model on the fastest accelerator that works here (plan Part 2.8), always able to fall back to the CPU. The
 * first load tries each one and keeps the result until [environment] (system build and runtime version) changes. An
 * accelerator is noted before it is tried, so one that crashed the app is not tried again.
 */
class AcceleratedLoader(
    private val provider: LanguageModelProvider,
    store: FileStore,
    private val environment: String,
) {
    private val records = AcceleratorRecords(store)

    suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppError? {
        // A new version of a model is measured afresh.
        var record = records.read(asset.id, "$environment ${asset.version}")
        val others = asset.accelerators - Accelerator.CPU - record.failed
        val chosen = record.chosen
        if (chosen != null && (chosen == Accelerator.CPU || chosen in others)) {
            val error = loadOn(chosen, asset, file, config)
            if (error == null || chosen == Accelerator.CPU) return error
            record = record.copy(chosen = null, failed = record.failed + chosen)
            records.write(asset.id, record)
        }
        val usable = others - record.failed
        if (usable.isEmpty()) return loadOn(Accelerator.CPU, asset, file, config)
        return choose(listOf(Accelerator.CPU) + usable, record, asset, file, config)
    }

    suspend fun unload() = provider.unload()

    private suspend fun choose(
        candidates: List<Accelerator>,
        start: AcceleratorRecord,
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppError? {
        var record = start
        val speeds = mutableMapOf<Accelerator, Double>()
        for (candidate in candidates) {
            records.write(asset.id, record.copy(trying = candidate))
            val error = loadOn(candidate, asset, file, config)
            // If the CPU cannot load it, nothing is wrong with the accelerators: record nothing.
            if (error != null && candidate == Accelerator.CPU) {
                records.write(asset.id, record)
                return error
            }
            val speed = if (error == null) trial() else null
            if (speed != null) speeds[candidate] = speed
            if (speed == null && candidate != Accelerator.CPU) record = record.copy(failed = record.failed + candidate)
            records.write(asset.id, record)
        }
        val cpu = speeds[Accelerator.CPU] ?: 0.0
        val faster = speeds.filter { it.key != Accelerator.CPU && it.value > cpu * WORTH_IT }
        val best = faster.maxByOrNull { it.value }?.key ?: Accelerator.CPU
        val error = loadOn(best, asset, file, config)
        if (error == null) records.write(asset.id, record.copy(chosen = best))
        return error
    }

    private suspend fun loadOn(
        accelerator: Accelerator,
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppError? = (provider.load(asset, file, config.copy(accelerator = accelerator)) as? AppResult.Err)?.error

    /** Tokens a second on a fixed question, or null when the reply fails or is wrong (garbled output counts). */
    private suspend fun trial(): Double? {
        val session = (provider.createSession() as? AppResult.Ok)?.value ?: return null
        val request =
            GenerationRequest(
                listOf(ChatMessage(Role.USER, "What is 2 plus 3? Reply with the number.")),
                maxTokens = TRIAL_TOKENS,
                sampling = SamplingParams(temperature = 0.0),
            )
        val events = session.use { it.generate(request).toList() }
        val reply = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
        if (events.lastOrNull() !is GenerationEvent.Completed || "5" !in reply) return null
        val metrics = events.filterIsInstance<GenerationEvent.Metrics>().lastOrNull() ?: return 0.0
        return metrics.outputTokens * MS_PER_SECOND / metrics.totalMs.coerceAtLeast(1)
    }

    private companion object {
        const val TRIAL_TOKENS = 16
        const val MS_PER_SECOND = 1000.0

        /** An accelerator must beat the CPU clearly; a small gain does not repay its memory and failure risk. */
        const val WORTH_IT = 1.2
    }
}
