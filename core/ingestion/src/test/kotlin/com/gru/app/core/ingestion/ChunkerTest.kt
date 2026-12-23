package com.gru.app.core.ingestion

import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.PageBlock
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChunkerTest {
    @get:Rule val folder = TemporaryFolder()

    private var runs = 0

    /** Pages through the structure rules and the chunker, sized in words. */
    private fun chunk(
        vararg texts: String,
        config: ChunkingConfig = ChunkingConfig(30, 0),
        blocks: List<PageBlock> = emptyList(),
    ): List<DocumentChunk> =
        runBlocking {
            val store = MemoryStore()
            val files = FileStore(folder.newFolder("${runs++}"), reserveBytes = 10).also { it.ensureLayout() }
            val document = Document("d", "Matter", "h", 1, 1)
            store.insert(document)
            val pages = texts.mapIndexed { i, text -> DocumentPage("d", i + 1, text) }
            pages.forEach { store.addPage(it, 1, if (it.number == 1) blocks else emptyList()) }
            val structure = Structures(store, files) { PdfLayout() }.of(document)
            Chunker(config).chunk(pages, structure, 1, "3")
        }

    private fun words(text: String) = text.split(Regex("\\s+")).filter(String::isNotEmpty)

    private val sample =
        "# Matter\n" +
            "Matter takes up room. It has mass.\n" +
            "## Density\n" +
            "Density is defined as the mass of each unit of volume.\n" +
            "It is found by weighing a measured volume.\n" +
            "- iron is heavy\n- cork is light\n" +
            "# Energy"

    @Test
    fun goldenChunksOfASmallDocument() {
        val golden =
            chunk(sample, "Energy is never lost.").map { listOf(it.page, it.sectionPath, it.type.name, it.text) }
        assertEquals(
            listOf(
                listOf(1, "Matter", "PARAGRAPH", "Matter takes up room. It has mass."),
                listOf(
                    1,
                    "Matter > Density",
                    "DEFINITION",
                    "Density is defined as the mass of each unit of volume.\n" +
                        "It is found by weighing a measured volume.\n- iron is heavy\n- cork is light",
                ),
                listOf(2, "Energy", "PARAGRAPH", "Energy is never lost."),
            ),
            golden,
        )
    }

    @Test
    fun nothingIsEmptyLostOrOutOfOrder() {
        val long = (1..40).joinToString(" ") { "Sentence number $it says one thing." }
        val pages = arrayOf(sample, "$long\nA heading alone\n", "# Last\nThe end.")
        val chunks = chunk(*pages)
        assertTrue(chunks.all { it.text.isNotBlank() && it.id.isNotEmpty() && it.contentHash.isNotEmpty() })
        assertEquals(chunks.indices.toList(), chunks.map { it.position })
        assertEquals(chunks.map { it.page }.sorted(), chunks.map { it.page })
        assertEquals(chunks.size, chunks.map { it.id }.toSet().size)
        assertEquals(listOf(null) + chunks.dropLast(1).map { it.id }, chunks.map { it.previousId })
        assertEquals(chunks.drop(1).map { it.id } + null, chunks.map { it.nextId })
        val kept = chunks.flatMap { words(it.text) + words(it.sectionPath) }.toSet()
        val lost = pages.flatMap { words(it) }.filterNot { it.trim('#').isEmpty() || it == ">" || it in kept }
        assertEquals(emptyList<String>(), lost)
        assertTrue(chunks.all { words(it.text).size <= 60 })
    }

    @Test
    fun aHeadingWithNothingUnderItIsStillFound() {
        val chunks = chunk("# Summary", "# Next\nText here.")
        assertEquals(listOf("Summary", "Text here."), chunks.map { it.text })
        assertEquals(listOf(1, 2), chunks.map { it.page })
    }

    @Test
    fun aCutParagraphCanRepeatItsLastSentence() {
        val text = "# A\n" + (1..6).joinToString(" ") { "Point $it is made here now." }
        val without = chunk(text, config = ChunkingConfig(12, 0)).map { it.text }
        val with = chunk(text, config = ChunkingConfig(18, 1)).map { it.text }
        assertEquals(3, without.size)
        assertTrue(with.zipWithNext().all { (a, b) -> b.startsWith(a.substringAfterLast("now. ")) })
    }

    @Test
    fun aFormulaStaysWithTheTextAroundIt() {
        val formula = PageBlock(BlockType.FORMULA, "F = m a", 0f, 0f, 1f, 1f)
        val text = "The force on a body is given by this rule.\nF = m a\nwhere m is the mass in kilograms."
        val chunks = chunk(text, config = ChunkingConfig(12, 0), blocks = listOf(formula))
        assertEquals(1, chunks.size)
        assertEquals(ElementType.FORMULA, chunks.single().type)
    }

    @Test
    fun aLongTableIsCutBetweenRowsAndKeepsItsHeader() {
        val rows = "Name\tDensity\n" + (1..12).joinToString("\n") { "item$it\t$it.5" }
        val table = PageBlock(BlockType.TABLE, rows, 0f, 0f, 1f, 1f)
        val chunks = chunk(rows.replace('\t', ' '), config = ChunkingConfig(10, 0), blocks = listOf(table))
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.type == ElementType.TABLE && it.text.startsWith("Name\tDensity\n") })
        assertEquals((1..12).map { "item$it" }, chunks.flatMap { it.text.lines().drop(1) }.map { it.substringBefore('\t') })
    }

    @Test
    fun codeKeepsItsLinesAndItsCommentsAreNotHeadings() {
        val chunks = chunk("# Loops\nThis counts:\n```\n# start at one\n  n = 1\n```\nThen it stops.")
        assertEquals(listOf("Loops"), chunks.map { it.sectionPath }.distinct())
        val code = chunks.single { "n = 1" in it.text }
        assertTrue(code.text.contains("```\n# start at one\n  n = 1\n```") && code.type == ElementType.CODE)
    }

    @Test
    fun unchangedTextKeepsItsIdWhenSomethingBeforeItChanges() {
        val before = chunk("# A\nFirst part.\n# B\nSecond part.")
        val after = chunk("# A\nFirst part, rewritten.\nAnd longer.\n# B\nSecond part.")
        assertEquals(before.last().id, after.last().id)
        assertTrue(before.first().id != after.first().id)
    }

    @Test
    fun emptyPagesGiveNoChunks() {
        assertEquals(0, chunk("", "  \n ").size)
    }
}
