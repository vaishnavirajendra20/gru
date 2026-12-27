package com.gru.app.core.database

import android.util.Log
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.Folder
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.PageTemplate
import com.gru.app.core.model.SourceLink
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

private const val MANY_PAGES = 500
private const val BLOCKS = 20
private const val SLOWEST_MS = 500L

class NotebookStoreTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.filesDir, "notebook-test.db")

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), GruDatabase::class)

    private var database: GruDatabase? = null
    private lateinit var documents: DocumentStore
    private lateinit var notebooks: NotebookStore
    private lateinit var blocks: NoteBlockStore
    private lateinit var library: LibraryStore
    private var ids = 0

    @Before
    fun clean() {
        file.delete()
    }

    private fun start() {
        val open = GruDatabase.open(instrumentation.targetContext, file)
        database = open
        documents = RoomDocumentStore(open.documents(), open.chunks())
        notebooks = RoomNotebookStore(open.notebooks())
        blocks = RoomNoteBlockStore(open.noteBlocks(), open.noteSnapshots())
        library = RoomLibraryStore(open.library(), open.filing())
    }

    @After
    fun close() {
        database?.close()
    }

    private suspend fun notebook(name: String = "Biology") = notebooks.create(name, null) { "id${ids++}" }

    private suspend fun firstPage(notebook: Notebook) = notebooks.pages(notebook.id).first().first()

    private fun text(
        id: String,
        words: String,
    ) = NoteBlock(id, "", 0, BlockKind.TEXT, words)

    @Test
    fun migratesFromVersion14() {
        helper.createDatabase(14).close()
        helper.runMigrationsAndValidate(15, listOf(MIGRATION_14_15)).close()
    }

    @Test
    fun migratesFromVersion15() {
        helper.createDatabase(15).close()
        helper.runMigrationsAndValidate(16, listOf(MIGRATION_15_16)).close()
    }

    @Test
    fun migratesFromVersion16() {
        helper.createDatabase(16).close()
        helper.runMigrationsAndValidate(17, listOf(MIGRATION_16_17)).close()
    }

    @Test
    fun migratesFromVersion17() {
        helper.createDatabase(17).close()
        helper.runMigrationsAndValidate(18, listOf(MIGRATION_17_18)).close()
    }

    @Test
    fun aPageIsReadBackAsWrittenAndGoesWithItsNotebook() =
        runBlocking {
            start()
            val notebook = notebook()
            val page = firstPage(notebook).copy(title = "Cells", template = PageTemplate.GRID)
            notebooks.save(page)
            blocks.append(page.id, listOf(text("a", "Osmosis")))
            blocks.append(page.id, listOf(NoteBlock("b", "", 0, BlockKind.AI, "Water moves.")))

            assertEquals(page, firstPage(notebook))
            assertEquals(listOf("a" to 0, "b" to 1), blocks.of(page.id).map { it.id to it.position })
            // Saving the notebook again must not take its pages with it.
            notebooks.save(notebook.copy(name = "Science"))
            assertEquals(2, blocks.of(page.id).size)

            notebooks.delete(notebook.id)

            assertTrue(notebooks.pages(notebook.id).first().isEmpty())
            assertTrue(blocks.of(page.id).isEmpty())
        }

    @Test
    fun removingAFileKeepsTheNotesAndSaysItsSourceIsGone() =
        runBlocking {
            start()
            documents.insert(Document("d", "Book", "hash", 1, 1, DocumentState.READY, pageCount = 9))
            val page = firstPage(notebook())
            val link = SourceLink("d", 4, "mark")
            blocks.append(page.id, listOf(NoteBlock("a", "", 0, BlockKind.EXCERPT, "cells divide", link = link)))
            blocks.snapshot(page.id, 1)

            documents.delete("d")

            val kept = blocks.of(page.id).single()
            assertEquals("cells divide" to SourceLink(null, 4, "mark"), kept.text to kept.link)
            // An older version still names the file; bringing it back must not fail or revive the link.
            blocks.delete("a")
            blocks.restore(page.id, blocks.snapshots(page.id).last().id, 2)
            assertEquals(SourceLink(null, 4, "mark"), blocks.of(page.id).single().link)
        }

    @Test
    fun earlierVersionsCanBeBroughtBackAndOnlyFiftyAreKept() =
        runBlocking {
            start()
            val page = firstPage(notebook())
            blocks.snapshot(page.id, 0)
            assertTrue(blocks.snapshots(page.id).isEmpty())
            blocks.append(page.id, listOf(text("a", "version 0")))
            repeat(52) {
                blocks.setText("a", "version $it")
                blocks.snapshot(page.id, it.toLong())
                blocks.snapshot(page.id, it + 100L)
            }
            assertEquals((51 downTo 2).map { "version $it" }, blocks.snapshots(page.id).map { it.blocks.single().text })

            blocks.setText("a", "now")
            blocks.restore(page.id, blocks.snapshots(page.id).last().id, 50)

            assertEquals("version 2", blocks.of(page.id).single().text)
            assertEquals(
                "now",
                blocks
                    .snapshots(page.id)
                    .first()
                    .blocks
                    .single()
                    .text,
            )
        }

    @Test
    fun removingAFolderMovesItsNotebooksUp() =
        runBlocking {
            start()
            listOf(Folder("a", "Science"), Folder("b", "Physics", "a")).forEach { library.save(it) }
            val notebook = notebook().copy(folderId = "b")
            notebooks.save(notebook)

            library.removeFolder("b")

            assertEquals(
                "a",
                notebooks
                    .notebooks()
                    .first()
                    .single()
                    .folderId,
            )
        }

    @Test
    fun searchTakesTheWordsAsTheyAreTyped() =
        runBlocking {
            start()
            val page = firstPage(notebook())
            blocks.append(page.id, listOf(text("a", "50% of the cells"), text("b", "500 cells")))

            assertEquals(listOf("50% of the cells"), notebooks.search("50%").map { it.words })
            assertEquals(2, notebooks.search("CELLS").size)
            assertTrue(notebooks.search("c_lls").isEmpty())
            assertTrue(notebooks.search("  ").isEmpty())
            notebooks.save(NotePage(page.id, page.notebookId, 0, "Diffusion"))
            assertEquals("" to "Diffusion", notebooks.search("diffu").single().let { it.words to it.pageTitle })
        }

    @Test
    fun aLargeNotebookOpensAndSearchesQuickly() =
        runBlocking {
            start()
            val notebook = notebook()
            val words = "The membrane lets water through but holds back larger molecules. ".repeat(8).trim()
            repeat(MANY_PAGES) { number ->
                val page = NotePage("p$number", notebook.id, number + 1)
                notebooks.save(page)
                blocks.save(List(BLOCKS) { NoteBlock("$number-$it", page.id, it, BlockKind.TEXT, "$words $number") })
            }
            val timings =
                listOf<Pair<String, suspend () -> Int>>(
                    "page list" to { notebooks.pages(notebook.id).first().size },
                    "one page" to { blocks.of("p250").size },
                    "search" to { notebooks.search("molecules. 499").size },
                )
            for ((name, read) in timings) {
                val begin = System.nanoTime()
                val found = read()
                val took = (System.nanoTime() - begin) / 1_000_000
                Log.i("NOTEBOOK", "$name in $MANY_PAGES pages: $took ms, $found rows")
                assertTrue("$name found nothing", found > 0)
                assertTrue("$name took $took ms", took < SLOWEST_MS)
            }
        }
}
