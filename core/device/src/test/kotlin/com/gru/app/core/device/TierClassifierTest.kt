package com.gru.app.core.device

import com.gru.app.core.model.DeviceProfile
import com.gru.app.core.model.DeviceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TierClassifierTest {
    private val classifier = TierClassifier()

    private fun profile(
        ram: Int = 8_000,
        free: Int = 4_000,
        storage: Int = 50_000,
        cores: Int = 8,
        is64: Boolean = true,
        sdk: Int = 36,
        score: Double? = 1.5,
    ) = DeviceProfile(ram, free, storage, cores, is64, sdk, thermalStatusSupported = true, benchmarkScore = score)

    @Test
    fun midRamWithMidBenchmarkIsMid() {
        val r = classifier.classify(profile())
        assertEquals(DeviceTier.MID, r.tier)
        assertFalse(r.provisional)
    }

    @Test
    fun ramAloneNeverGivesHigh() {
        val r = classifier.classify(profile(ram = 16_000, free = 8_000, score = null))
        assertEquals(DeviceTier.MID, r.tier)
        assertTrue(r.provisional)
    }

    @Test
    fun highNeedsRamAndBenchmark() {
        assertEquals(DeviceTier.HIGH, classifier.classify(profile(ram = 12_000, free = 6_000, score = 2.5)).tier)
        assertEquals(DeviceTier.ENTRY, classifier.classify(profile(ram = 12_000, free = 6_000, score = 0.5)).tier)
    }

    @Test
    fun lowStorageCapsAtEntry() {
        assertEquals(DeviceTier.ENTRY, classifier.classify(profile(storage = 2_000)).tier)
    }

    @Test
    fun fewCoresCapsAtEntry() {
        assertEquals(DeviceTier.ENTRY, classifier.classify(profile(cores = 4)).tier)
    }

    @Test
    fun lowIdleRamCapsAtEntry() {
        assertEquals(DeviceTier.ENTRY, classifier.classify(profile(free = 1_000)).tier)
    }

    @Test
    fun unsupportedCasesCarryAReason() {
        listOf(profile(is64 = false), profile(sdk = 24), profile(ram = 2_000, free = 1_000)).forEach {
            val r = classifier.classify(it)
            assertEquals(DeviceTier.UNSUPPORTED, r.tier)
            assertEquals(1, r.reasons.size)
        }
    }
}
