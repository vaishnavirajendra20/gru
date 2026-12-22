package com.gru.app.core.model

/** Test and planning category of a device. Not a promise of support (master plan 3.6). */
enum class DeviceTier { UNSUPPORTED, ENTRY, MID, HIGH }

/**
 * Facts about a device that the classifier may use. Every field is something the platform reports or a benchmark
 * measures; none is guessed. [benchmarkScore] is null until the micro-benchmark has run on this device.
 */
data class DeviceProfile(
    val totalRamMb: Int,
    val availableRamMb: Int,
    val freeStorageMb: Int,
    val cpuCores: Int,
    val is64Bit: Boolean,
    val sdkInt: Int,
    val thermalStatusSupported: Boolean,
    val benchmarkScore: Double?,
)
