package com.gru.app.core.device

import com.gru.app.core.model.DeviceProfile
import com.gru.app.core.model.DeviceTier

/**
 * Thresholds for [TierClassifier]. Every value is DRAFT: it is a starting point to be replaced by measurement
 * (Part 1.5 runtimes, Part 2.10 tier measurement, device round Part 11.1). Do not treat them as support claims.
 */
data class TierThresholds(
    val minTotalRamMb: Int = 3_500,
    val midRamMb: Int = 6_500,
    val highRamMb: Int = 10_500,
    val minAvailableRamFraction: Double = 0.30,
    val minFreeStorageMb: Int = 6_000,
    val minCores: Int = 6,
    val minSdk: Int = 26,
    val midBenchmark: Double = 1.0,
    val highBenchmark: Double = 2.0,
)

/**
 * Rules plus a measured micro-benchmark. RAM alone never decides the tier: it sets a ceiling, other signals can only
 * lower it, and without a benchmark the result is capped at MID and marked provisional.
 */
class TierClassifier(
    private val t: TierThresholds = TierThresholds(),
) {
    fun classify(p: DeviceProfile): TierResult {
        val reasons = mutableListOf<String>()
        val blocked = unsupportedReason(p)
        if (blocked != null) return TierResult(DeviceTier.UNSUPPORTED, provisional = false, reasons = listOf(blocked))

        var tier = ramTier(p.totalRamMb)
        reasons += "RAM ${p.totalRamMb} MB gives a ceiling of $tier"

        if (p.availableRamMb < p.totalRamMb * t.minAvailableRamFraction) {
            tier = lower(tier, DeviceTier.ENTRY)
            reasons += "little RAM free at idle (${p.availableRamMb} MB), capped at ENTRY"
        }
        if (p.cpuCores < t.minCores) {
            tier = lower(tier, DeviceTier.ENTRY)
            reasons += "only ${p.cpuCores} CPU cores, capped at ENTRY"
        }
        if (p.freeStorageMb < t.minFreeStorageMb) {
            tier = lower(tier, DeviceTier.ENTRY)
            reasons += "low free storage (${p.freeStorageMb} MB), capped at ENTRY"
        }

        val score = p.benchmarkScore
        if (score == null) {
            tier = lower(tier, DeviceTier.MID)
            reasons += "no benchmark yet, capped at MID and provisional"
        } else {
            tier = lower(tier, benchmarkTier(score))
            reasons += "benchmark $score limits the tier to ${benchmarkTier(score)}"
        }
        return TierResult(tier, provisional = score == null, reasons = reasons)
    }

    private fun unsupportedReason(p: DeviceProfile): String? =
        when {
            !p.is64Bit -> "32-bit only device"
            p.sdkInt < t.minSdk -> "Android API ${p.sdkInt} is below ${t.minSdk}"
            p.totalRamMb < t.minTotalRamMb -> "RAM ${p.totalRamMb} MB is below ${t.minTotalRamMb} MB"
            else -> null
        }

    private fun ramTier(mb: Int): DeviceTier =
        when {
            mb >= t.highRamMb -> DeviceTier.HIGH
            mb >= t.midRamMb -> DeviceTier.MID
            else -> DeviceTier.ENTRY
        }

    private fun benchmarkTier(score: Double): DeviceTier =
        when {
            score >= t.highBenchmark -> DeviceTier.HIGH
            score >= t.midBenchmark -> DeviceTier.MID
            else -> DeviceTier.ENTRY
        }

    private fun lower(
        a: DeviceTier,
        b: DeviceTier,
    ): DeviceTier = if (a.ordinal <= b.ordinal) a else b
}
