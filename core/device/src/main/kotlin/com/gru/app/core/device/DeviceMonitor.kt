package com.gru.app.core.device

import com.gru.app.core.model.DeviceProfile
import kotlinx.coroutines.flow.Flow

enum class ThermalStatus { UNKNOWN, NONE, LIGHT, MODERATE, SEVERE, CRITICAL }

/** What the rest of the app may ask about the device. */
interface DeviceMonitor {
    fun profile(benchmarkScore: Double? = null): DeviceProfile

    /** 0 to 100, or null when the device does not report it. */
    fun batteryPercent(): Int?

    fun charging(): Boolean = false

    val memoryPressure: Flow<MemoryPressure>

    val powerSave: Flow<Boolean>

    /** Emits [ThermalStatus.UNKNOWN] once on Android versions without thermal status (below 10). */
    val thermalStatus: Flow<ThermalStatus>
}
