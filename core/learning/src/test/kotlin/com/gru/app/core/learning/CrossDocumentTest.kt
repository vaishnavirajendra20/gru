package com.gru.app.core.learning

import com.gru.app.core.diagram.Extractor
import com.gru.app.core.diagram.Passage
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.StudyConcept
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CrossDocumentTest {
    private fun source(
        concept: String,
        document: String,
        quote: String,
    ) = ConceptSource(concept, document, 1, quote, true)

    /**
     * The gold pairs, read from each file's text as the app would. A warning must never be wrong; a disagreement
     * worded differently may be missed, and how many are is written out.
     */
    @Test
    fun `the cross-document set`() {
        var missed = 0
        var unread = 0
        val cases =
            File("../../datasets/cross-document/v1/cases.jsonl").readLines().map { Json.parseToJsonElement(it).jsonObject }
        val report =
            cases.map { case ->
                fun text(name: String) = case.getValue(name).jsonPrimitive.content
                // Each file is read on its own, as the app reads them.
                val read =
                    listOf("a" to "first", "b" to "second").map { (file, name) ->
                        Concepts.gather(Extractor.read(listOf(Passage(file, 1, file, text(name)))))
                    }
                val concepts = read.flatMap { it.concepts }.distinctBy { it.id }
                val sources = read.flatMap { it.sources }
                val found =
                    CrossDocument.definitions(concepts, sources).firstOrNull { it.concept.id == text("term") }
                val got = found?.agreement
                val expected = Agreement.valueOf(text("expect"))
                if (got == null) unread++
                if (expected == Agreement.DISAGREE && got != Agreement.DISAGREE) missed++
                assertTrue("false warning: ${text("id")}", expected == Agreement.DISAGREE || got != Agreement.DISAGREE)
                "${text("id")} expected $expected got ${got ?: "NOT READ"} ${sources.map { it.conceptId to it.defines }}"
            }
        File("build").mkdirs()
        File("build/cross-document.txt").writeText(
            (report + "disagreements missed: $missed; pairs not read as two definitions: $unread of ${cases.size}")
                .joinToString("\n", postfix = "\n"),
        )
    }

    @Test
    fun `other names, comparison and each file kept apart`() {
        val concepts = listOf(StudyConcept("speed", "Speed"), StudyConcept("rapidity", "Rapidity"), StudyConcept("mole", "Mole"))
        val sources =
            listOf(
                source("speed", "a", "Speed is the distance moved each second."),
                source("rapidity", "b", "Rapidity is the distance moved each second."),
                source("mole", "a", "A mole is a count of particles."),
                source("mole", "b", "A mole is a fixed number of particles."),
            )
        assertEquals(listOf("speed" to "rapidity"), CrossDocument.otherNames(concepts, sources).map { it.first.id to it.second.id })
        assertEquals(
            listOf("a", "b"),
            CrossDocument
                .definitions(concepts, sources)
                .single()
                .sources
                .map { it.documentId },
        )
        val compared = CrossDocument.compare(concepts, sources, "a", "b")
        assertEquals(listOf("mole"), compared.shared.map { it.id })
        assertEquals(listOf("speed"), compared.onlyFirst.map { it.id })
        assertEquals(listOf("rapidity"), compared.onlySecond.map { it.id })
    }
}
