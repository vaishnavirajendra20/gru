package com.gru.app.core.modelmanager

import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FeatureReportTest {
    private fun models(
        fit: Fit = Fit.GOOD,
        installed: (com.gru.app.core.model.CatalogueModel) -> Boolean,
    ) = ModelCatalogue.models.map {
        ModelStatus(it, if (installed(it)) ModelState.Installed else ModelState.NotInstalled, fit = fit)
    }

    private fun levels(models: List<ModelStatus>) = featureReport(models).associate { it.feature to it.level }

    @Test
    fun withNothingAddedOnlyTheFallbacksWork() {
        val levels = levels(models { false })

        assertEquals(Level.OFF, levels[Feature.TUTOR])
        assertEquals(Level.REDUCED, levels[Feature.SEARCH])
        assertEquals(Level.OFF, levels[Feature.HANDWRITING])
        assertEquals(Level.REDUCED, levels[Feature.TEST_WRITING])
    }

    @Test
    fun withEverythingAddedEverythingIsFull() {
        assertEquals(setOf(Level.FULL), levels(models { true }).values.toSet())
    }

    @Test
    fun halfOfATwoFileReaderIsNoReader() {
        val levels = levels(models { it.asset.id == "ppocrv5-mobile-det" || it.asset.family == "ppocrv6" })

        assertEquals(Level.OFF, levels[Feature.SCANS])
        assertEquals(Level.REDUCED, levels[Feature.HANDWRITING])
    }

    @Test
    fun aDeviceThatCannotRunItSaysSoRatherThanAskingForAFile() {
        val report = featureReport(models(Fit.UNSUPPORTED) { true })

        val tutor = report.first { it.feature == Feature.TUTOR }
        assertEquals(Level.OFF, tutor.level)
        assertFalse(tutor.canRun)
        assertEquals(1, ModelCatalogue.models.count { it.asset.purpose == ModelPurpose.LANGUAGE })
    }
}
