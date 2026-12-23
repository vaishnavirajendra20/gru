package com.gru.app.core.ingestion

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.DocumentElement
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.DocumentStructure
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.HeadingSource
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The parts of an import that need Android: drawing reader PDFs and straightening a photographed page. */
class DerivedPdfTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val cache get() = context.cacheDir

    @Test
    fun aTextPageCanBeShownAndItsPassageFoundAgain() {
        val pages = listOf("Cells\nThe nucleus holds the DNA.", "Plants\n" + "Leaves make glucose.\n".repeat(80))
        val file = File(cache, "text.pdf")
        file.outputStream().use { AndroidDerivedPdf().write(DocumentType.TEXT, emptyList(), pages, it) }
        val shown = PdfPages.open(file)!!
        assertEquals(2, shown.count)
        shown.close()
        val read = mutableListOf<String>()
        assertNull(runBlocking { PdfBoxTextExtractor(context).extract(file, 1) { _, _, page -> read += page.text } })
        assertTrue(read[0], "nucleus holds the DNA" in read[0])
        assertTrue(PdfPassageLocator.locate(file, 1, "The nucleus holds the DNA.").isNotEmpty())
    }

    /** D-035: a highlight should mark a passage, not most of a page. */
    @Test
    fun everyChunkIsFoundOnItsPageAndMarksOnlyPartOfIt() {
        val paragraph = "Leaves are wide and flat so that they catch light. Small openings let gases move in and out."
        val text = "# Plants\n\n" + (1..6).joinToString("\n\n") { "## Part $it\n\nPoint $it. $paragraph" }
        PdfBoxTextExtractor(context) // sets PdfBox up
        val file = File(cache, "chunks.pdf")
        file.outputStream().use { AndroidDerivedPdf().write(DocumentType.MARKDOWN, emptyList(), listOf(text), it) }
        val elements =
            (1..6).map { DocumentElement(1, ElementType.PARAGRAPH, "Point $it. $paragraph", it - 1) }
        val sections = (1..6).map { DocumentSection(it - 1, null, 1, "Part $it", 1, 1, HeadingSource.INFERRED) }
        val chunks = Chunker().chunk(listOf(DocumentPage("d", 1, text)), DocumentStructure(sections, elements))
        assertEquals(6, chunks.size)
        chunks.forEach { chunk ->
            val boxes = PdfPassageLocator.locate(file, 1, chunk.text)
            assertTrue("not found: ${chunk.text}", boxes.isNotEmpty())
            assertTrue("marks too much", boxes.maxOf { it.bottom } - boxes.minOf { it.top } < 0.15f)
        }
    }

    @Test
    fun theWordHeadingMarkerIsNotDrawn() {
        val file = File(cache, "word.pdf")
        file.outputStream().use { AndroidDerivedPdf().write(DocumentType.DOCX, emptyList(), listOf("# Forces\nPush # pull."), it) }
        val read = mutableListOf<String>()
        assertNull(runBlocking { PdfBoxTextExtractor(context).extract(file, 1) { _, _, page -> read += page.text } })
        assertEquals(listOf("Forces", "Push # pull."), read.single().lines().map(String::trim))
    }

    @Test
    fun aPhotographedPageIsFoundStraightenedAndDrawn() {
        val photo = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        photo.eraseColor(Color.BLACK)
        for (x in 80 until 320) for (y in 40 until 260) photo.setPixel(x, y, Color.WHITE)
        val files = FileStore(File(cache, "scan-test")).also { it.ensureLayout() }
        val scans = Scans(files)
        val saved = scans.save(photo, scans.detect(photo), "page")!!
        val page = scans.load(saved)!!
        assertEquals(240.0, page.width.toDouble(), 6.0)
        assertEquals(220.0, page.height.toDouble(), 6.0)
        assertTrue(Color.red(page.getPixel(page.width / 2, page.height / 2)) > 200)

        val pdf = File(cache, "scan.pdf")
        pdf.outputStream().use { AndroidDerivedPdf().write(DocumentType.IMAGE, listOf(saved, saved), listOf("", ""), it) }
        val shown = PdfPages.open(pdf)!!
        assertEquals(2, shown.count)
        shown.close()
    }
}
