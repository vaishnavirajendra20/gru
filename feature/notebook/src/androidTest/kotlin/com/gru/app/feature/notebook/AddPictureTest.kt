package com.gru.app.feature.notebook

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.create
import com.gru.app.core.model.BlockKind
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/** Adding a picture to a page (plan T4.6.2): the copy is the app's own, and what is not a picture is refused. */
class AddPictureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val notebooks = NotebookStore.open(context)
    private val blocks = NoteBlockStore.open(context)
    private val files = FileStore(File(context.cacheDir, "add-picture").apply { deleteRecursively() })

    @Test
    fun aPictureIsCopiedInAndAnythingElseIsRefused() =
        runBlocking {
            files.ensureLayout()
            val newId = { UUID.randomUUID().toString() }
            val notebook = notebooks.create("Pictures", null, newId)
            val page =
                notebooks
                    .pages(notebook.id)
                    .first()
                    .first()
                    .id
            val content = PageContent(notebook.id, blocks, files, newId, System::currentTimeMillis)
            val bytes = ByteArrayOutputStream()
            Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, bytes)

            assertTrue(content.addPicture(page) { bytes.toByteArray().inputStream() })
            assertFalse(content.addPicture(page) { "not a picture".byteInputStream() })
            assertFalse(content.addPicture(page) { null })

            val held = blocks.of(page).single()
            assertEquals(BlockKind.IMAGE, held.kind)
            val copy = files.resolve(StorageArea.NOTEBOOKS, checkNotNull(held.image))
            assertArrayEquals(bytes.toByteArray(), copy.readBytes())
            assertEquals(1, copy.parentFile?.listFiles()?.size)
            notebooks.delete(notebook.id)
        }
}
