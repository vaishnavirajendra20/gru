package com.gru.app.core.ingestion

import com.gru.app.core.model.BlockType
import com.gru.app.core.model.ConceptKind
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.HeadingSource
import com.gru.app.core.model.PageBlock
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StructureTest {
    @get:Rule val folder = TemporaryFolder()

    private fun pages(vararg texts: String) = texts.mapIndexed { i, text -> DocumentPage("d", i + 1, text) }

    private fun titles(headings: List<Heading>) = headings.map { Triple(it.level, it.title, it.page) }

    /** No orphans, children inside their parents, neighbours in page order. */
    private fun assertValid(
        sections: List<DocumentSection>,
        pageCount: Int,
    ) {
        sections.forEach { section ->
            assertTrue(section.startPage in 1..section.endPage && section.endPage <= pageCount)
            val parent = section.parent?.let { sections[it] }
            if (parent == null) {
                assertEquals(1, section.level)
            } else {
                assertTrue(parent.id < section.id && parent.level == section.level - 1)
                assertTrue(section.startPage >= parent.startPage && section.endPage <= parent.endPage)
            }
            val next = sections.drop(section.id + 1).firstOrNull { it.parent == section.parent }
            if (next != null) assertTrue(section.endPage <= next.startPage)
        }
    }

    @Test
    fun bookmarksAreUsedBeforeAnythingElse() {
        val outline = listOf(OutlineEntry(1, "Cells", 1), OutlineEntry(2, "Membranes", 2), OutlineEntry(1, "Energy", 3))
        val found = Headings.find(pages("CELLS\nText.", "Membranes\nText.", "Intro line.\nEnergy"), PdfLayout(outline))
        assertEquals(listOf(Triple(1, "Cells", 1), Triple(2, "Membranes", 2), Triple(1, "Energy", 3)), titles(found))
        assertEquals(HeadingSource.OUTLINE, found.first().source)
        val tree = Headings.sections(found, 3)
        assertValid(tree, 3)
        // "Energy" starts part way down page 3, so the chapter before still has the top of it.
        assertEquals(listOf(3, 3, 3), tree.map { it.endPage })
        assertEquals(listOf(null, 0, null), tree.map { it.parent })
    }

    @Test
    fun aContentsPageIsFollowedToTheHeadings() {
        val found =
            Headings.find(
                pages(
                    "Contents\nForces ........ 1\n1.1 Friction ........ 1\nEnergy 2",
                    "Forces\nA force is a push.\n1.1 Friction\nIt resists.",
                    "Energy\nEnergy is conserved.",
                ),
                PdfLayout(),
            )
        assertEquals(listOf(Triple(1, "Forces", 2), Triple(2, "1.1 Friction", 2), Triple(1, "Energy", 3)), titles(found))
        assertEquals(HeadingSource.CONTENTS, found.first().source)
    }

    @Test
    fun sizeAndWeightShowHeadingsAndTheirDepth() {
        val body = "This sentence is ordinary body text of the book."
        val text = "Forces\n$body\n$body\nFriction\n$body\nA word in passing\n$body"
        val styled =
            text.lines().map {
                when (it) {
                    "Forces" -> StyledLine(it, 18f, true)
                    "Friction" -> StyledLine(it, 11f, true)
                    else -> StyledLine(it, 11f, false)
                }
            }
        val found = Headings.find(pages(text), PdfLayout(lines = mapOf(1 to styled)))
        assertEquals(listOf(Triple(1, "Forces", 1), Triple(2, "Friction", 1)), titles(found))
    }

    @Test
    fun markdownAndNumberingGiveLevelsWithoutStyles() {
        val found = Headings.find(pages("# Cells\nSmall.\n### Walls\nStiff.\n2.3 Osmosis\nWater moves."), PdfLayout())
        assertEquals(listOf(1 to "Cells", 3 to "Walls", 2 to "2.3 Osmosis"), found.map { it.level to it.title })
        val tree = Headings.sections(found, 1)
        assertEquals(listOf(1, 2, 2), tree.map { it.level })
        assertValid(tree, 1)
    }

    @Test
    fun blocksAreToldApartAndConceptsAreExtracted() {
        val store = MemoryStore()
        val files = FileStore(folder.root, reserveBytes = 10).also { it.ensureLayout() }
        val table = PageBlock(BlockType.TABLE, "Iron\t7.9\nLead\t11.3", 0f, 0f, 1f, 1f)
        val text =
            "# Matter\n" +
                "Density is defined as the mass of each unit of volume of a material.\n" +
                "The change from liquid to gas is called evaporation.\n" +
                "- iron is heavy\n- cork is light\n" +
                "Figure 1: A block floating in water\n" +
                "Note: units matter.\n" +
                "Iron 7.9\nLead 11.3\n" +
                "Key terms: mass, volume."
        val structures = Structures(store, files) { PdfLayout() }
        val document = Document("d", "Matter", "h", 1, 1)
        val built =
            runBlocking {
                store.insert(document)
                store.addPage(DocumentPage("d", 1, text), 1, listOf(table))
                structures.of(document)
            }
        assertEquals(
            listOf("DEFINITION", "LIST", "FIGURE_CAPTION", "CALLOUT", "TABLE", "PARAGRAPH"),
            built.elements.map { it.type.name },
        )
        assertTrue(built.elements.all { it.section == 0 })
        assertEquals(table.text, built.elements.first { it.type == ElementType.TABLE }.text)
        assertEquals(listOf("Density", "evaporation"), built.concepts.filter { it.kind == ConceptKind.DEFINITION }.map { it.term })
        assertEquals(listOf("mass", "volume"), built.concepts.filter { it.kind == ConceptKind.KEY_TERM }.map { it.term })
        assertEquals(STRUCTURE_PRODUCER to false, built.producer to built.aiDerived)
        // The second time it is read back from the files.
        assertEquals(built, runBlocking { structures.of(document) })
        assertTrue(files.resolve(com.gru.app.core.storage.StorageArea.DOCUMENTS, "d/structure.json").isFile)
    }
}
