package com.gru.app.core.ingestion

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.append
import com.gru.app.core.database.create
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream

/** "Export all" takes the notebooks too; an export of chosen files does not. */
class NotesExportTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val documents = DocumentStore.open(context)
    private val notebooks = NotebookStore.open(context)
    private val blocks = NoteBlockStore.open(context)
    private val files = FileStore(File(context.cacheDir, "notes-export"))
    private val export =
        LibraryExport(
            files,
            documents,
            LibraryStore.open(context),
            LibraryFeed.open(context),
            AnnotationStore.open(context),
            NotesExport(files, notebooks, blocks, documents),
        )

    private suspend fun entries(ids: Set<String>?): Map<String, String> {
        val out = ByteArrayOutputStream()
        export.write(ids, out)
        return ZipInputStream(out.toByteArray().inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes().decodeToString() }
        }
    }

    @Test
    fun everythingIncludesTheNotebooks() =
        runBlocking {
            val newId = { UUID.randomUUID().toString() }
            val notebook = notebooks.create("Exported: notes", null, newId)
            val page =
                notebooks
                    .pages(notebook.id)
                    .first()
                    .first()
                    .id
            blocks.append(page, listOf(NoteBlock(newId(), page, 0, BlockKind.TEXT, "Ohm's law")))

            val all = entries(null)
            assertTrue("Ohm's law" in all.getValue("notebooks/Exported_ notes/notebook.json"))
            assertEquals(emptyMap<String, String>(), entries(emptySet()))
            notebooks.delete(notebook.id)
        }
}
