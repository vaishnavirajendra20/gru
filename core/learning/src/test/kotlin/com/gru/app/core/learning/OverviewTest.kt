package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.StudyConcept
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverviewTest {
    private val concepts = listOf(StudyConcept("force", "Force"))

    private fun answer(
        at: Long,
        share: Float,
        helped: Boolean = false,
    ) = Evidence("force", EvidenceSource.TEST, "$at", at, share = share, helped = helped)

    @Test
    fun `counts only, and no direction from a few answers`() {
        val few = Profile.topics(concepts, listOf(answer(1, 1f), answer(2, 0f)), 3)
        assertNull(overview(few, emptyList()).trend)
        val many = (1..6).map { answer(it.toLong(), if (it > 3) 1f else 0f) } + answer(7, 1f, helped = true)
        val made = overview(Profile.topics(concepts, many, 8), listOf(TestScore(2, 3, 5), TestScore(1, 0, 0)))
        assertEquals(Trend(0, 3, 3, 3), made.trend)
        assertEquals(1, made.practised)
        assertEquals(listOf(TestScore(2, 3, 5)), made.tests)
    }

    @Test
    fun `the export holds the record and leaves out what was removed`() {
        val text = learningExport(emptyList(), concepts, listOf(answer(1, 1f), answer(2, 0.25f).copy(removed = true)), emptyList())
        assertTrue("\"topic\": \"Force\"" in text)
        assertFalse("0.25" in text)
    }
}
