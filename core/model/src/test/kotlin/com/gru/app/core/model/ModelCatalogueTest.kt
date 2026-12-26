package com.gru.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogueTest {
    @Test
    fun everyLicenceIsOneTheAppCanShow() {
        // The models screen holds these texts; another licence needs its text added there first.
        val shown = setOf("apache-2.0", "mit")
        val other = ModelCatalogue.models.flatMap { it.releases }.filterNot { it.asset.licenceId in shown }
        assertTrue("no licence text for ${other.map { it.asset.id }}", other.isEmpty())
    }

    @Test
    fun everyKindOfModelTheAppUsesIsOffered() {
        assertEquals(ModelPurpose.entries.toSet(), ModelCatalogue.models.map { it.asset.purpose }.toSet())
    }

    @Test
    fun everyReleaseSaysWhatMemoryAndRuntimeItNeeds() {
        val releases = ModelCatalogue.models.flatMap { it.releases }
        assertTrue(releases.all { it.asset.minRamMb > 0 && it.asset.supportedProviders.isNotEmpty() })
    }
}
