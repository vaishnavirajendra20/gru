package com.gru.app.feature.notebook

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.InkFile
import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.Notebook
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

class NotebookExportTest {
    private val folder = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    private val picture =
        File(folder, "picture.png").also { file ->
            file.outputStream().use { Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    private val export = NotebookExport { picture }

    private val pages =
        listOf(
            ExportPage(
                NotePage("p", "n", 0, "Cells"),
                listOf(
                    NoteBlock("a", "p", 0, BlockKind.TEXT, "A long note about membranes.\n".repeat(120)),
                    NoteBlock("b", "p", 1, BlockKind.IMAGE, image = "n/b"),
                    NoteBlock("c", "p", 2, BlockKind.AI, "Water moves."),
                ),
                mapOf("c" to "Book, page 4"),
            ),
            ExportPage(NotePage("q", "n", 1), emptyList()),
        )

    @Test
    fun aLongPageCarriesOverToMoreSheetsOfThePdf() {
        val file = File(folder, "notes.pdf")
        file.outputStream().use { export.pdf(pages, mapOf(BlockKind.AI to "AI-generated"), it) }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { assertTrue("sheets: ${it.pageCount}", it.pageCount >= 4) }
        }
    }

    @Test
    fun handwritingIsOnThePdfAndInTheData() {
        val strokes = File(folder, "drawing.ink")
        val line = InkStroke(InkTool.PEN, Color.BLACK, 40f, listOf(InkPoint(100f, 100f), InkPoint(900f, 100f)))
        strokes.outputStream().use { InkFile.write(InkSheet(listOf(line)), it) }
        val drawn = listOf(ExportPage(NotePage("p", "n", 0), listOf(NoteBlock("d", "p", 0, BlockKind.INK, image = "n/d"))))
        val file = File(folder, "ink.pdf")
        file.outputStream().use { NotebookExport { strokes }.pdf(drawn, emptyMap(), it) }

        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                pdf.openPage(0).use { sheet ->
                    val shown = createBitmap(sheet.width, sheet.height).apply { eraseColor(Color.WHITE) }
                    sheet.render(shown, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    // The line lies a tenth of the drawing's width below the top margin.
                    val y = 48 + (sheet.width - 96) / 10
                    assertEquals(Color.BLACK, shown.getPixel(sheet.width / 2, y))
                    assertEquals(Color.WHITE, shown.getPixel(sheet.width / 2, y + 60))
                }
            }
        }

        val out = ByteArrayOutputStream()
        NotebookExport { strokes }.data(Notebook("n", "Ink"), drawn, out)
        val names = ZipInputStream(out.toByteArray().inputStream()).use { zip -> generateSequence { zip.nextEntry?.name }.toList() }
        assertEquals(listOf("drawings/d", "drawings/d.svg", "notebook.json"), names)
    }

    @Test
    fun theDataKeepsKindsSourcesAndPictures() {
        val out = ByteArrayOutputStream()
        export.data(Notebook("n", "Biology"), pages, out)
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(out.toByteArray().inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entries[it.name] = zip.readBytes() }
        }
        assertEquals(setOf("pictures/b", "notebook.json"), entries.keys)
        val written = JSONObject(String(entries.getValue("notebook.json")))
        val blocks = written.getJSONArray("pages").getJSONObject(0).getJSONArray("blocks")
        assertEquals("AI" to "Book, page 4", blocks.getJSONObject(2).let { it.getString("kind") to it.getString("source") })
    }
}
