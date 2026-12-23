package com.gru.app.core.device

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundWorkTest {
    @Test
    fun heatAlwaysPostponesAndLowPowerOnlyWithoutACharger() {
        val cases =
            listOf(
                postponeBackgroundWork(ThermalStatus.NONE, 80, false, false) to false,
                postponeBackgroundWork(ThermalStatus.MODERATE, null, false, false) to false,
                postponeBackgroundWork(ThermalStatus.SEVERE, 100, true, false) to true,
                postponeBackgroundWork(ThermalStatus.NONE, 15, false, false) to true,
                postponeBackgroundWork(ThermalStatus.NONE, 15, true, false) to false,
                postponeBackgroundWork(ThermalStatus.NONE, 80, false, true) to true,
                postponeBackgroundWork(ThermalStatus.UNKNOWN, 80, false, false) to false,
            )
        assertEquals(cases.map { it.second }, cases.map { it.first })
    }
}
