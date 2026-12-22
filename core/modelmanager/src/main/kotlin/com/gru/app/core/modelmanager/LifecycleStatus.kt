package com.gru.app.core.modelmanager

import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError

enum class LifecycleState { UNLOADED, LOADING, READY, BUSY, UNLOADING, FAILED }

/** Why the app took a model out of memory by itself. */
enum class UnloadReason { IDLE, MEMORY, HEAT }

data class LifecycleStatus(
    val state: LifecycleState = LifecycleState.UNLOADED,
    val modelId: String? = null,
    val accelerator: Accelerator? = null,
    /** The size of the model file, as a stand-in until memory is measured on devices. */
    val estimatedRamMb: Int? = null,
    /** Set while the model is out of memory but will be loaded again by the next request. */
    val paused: UnloadReason? = null,
    val error: AppError? = null,
    /** A model that was in memory when an earlier process died. */
    val interrupted: String? = null,
)

private const val DEFAULT_IDLE_MS = 300_000L

/** DRAFT values until battery and memory are measured on devices (D-010). */
data class LifecyclePolicy(
    val idleMs: Long = DEFAULT_IDLE_MS,
    /** Used instead while the battery is low or power saving is on. */
    val savingIdleMs: Long = 30_000L,
    val lowBatteryPercent: Int = 15,
)
