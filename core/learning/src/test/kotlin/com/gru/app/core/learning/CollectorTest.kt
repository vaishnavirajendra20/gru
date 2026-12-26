package com.gru.app.core.learning

import com.gru.app.core.diagram.Extractor
import com.gru.app.core.diagram.Passage
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.model.StudyConcept
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectorTest {
    private val concepts = listOf(StudyConcept("force", "Force"), StudyConcept("net force", "Net force"), StudyConcept("mass", "Mass"))

    @Test
    fun `ideas of a file are kept with the sentence that defines them`() {
        val text = "A catalyst is a substance that speeds up a reaction. Heat causes expansion."
        val gathered = Concepts.gather(Extractor.read(listOf(Passage("d", 2, "c", text))))
        val catalyst = gathered.sources.first { it.conceptId == "catalyst" }
        assertTrue(catalyst.defines)
        assertEquals(2, catalyst.page)
        assertTrue(gathered.concepts.any { it.id == "expansion" })
    }

    @Test
    fun `names are found whole, singular or plural, longest first`() {
        assertEquals(listOf("net force", "force"), mentioned("The net forces on it.", concepts).map { it.id })
        assertEquals(emptyList<String>(), mentioned("A massive forceps.", concepts).map { it.id })
    }

    @Test
    fun `reading only reaches the pages reached and says nothing about skill`() {
        val sources = listOf(ConceptSource("force", "d", 1, "q", true), ConceptSource("mass", "d", 9, "r", true))
        val seen = Collector.read(sources, "d", 3, 5)
        assertEquals(listOf("force"), seen.map { it.conceptId })
        assertNull(seen.single().share)
    }

    @Test
    fun `a shown solution is not the student's answer`() {
        fun share(attempt: StudentAttempt) = Collector.tutor(concepts, attempt).single().share
        assertEquals(1f, share(StudentAttempt("d", "Find the mass", level = 0, finished = true)))
        assertNull(share(StudentAttempt("d", "Find the mass", level = 6, finished = true)))
        assertEquals(0f, share(StudentAttempt("d", "Find the mass", level = 1, failed = 2)))
    }

    @Test
    fun `a topic seems hard only after repeated wrong answers, and removed evidence is not counted`() {
        fun answer(
            id: String,
            share: Float,
            removed: Boolean = false,
        ) = Evidence("mass", EvidenceSource.TEST, id, id.toLong(), share = share, removed = removed)
        assertFalse(Profile.topics(concepts, listOf(answer("1", 0f)), 9).single().seemsHard)
        assertTrue(Profile.topics(concepts, listOf(answer("1", 0f), answer("2", 0.2f), answer("3", 1f)), 9).single().seemsHard)
        assertTrue(Profile.topics(concepts, listOf(answer("1", 1f, removed = true)), 9).isEmpty())
    }
}
