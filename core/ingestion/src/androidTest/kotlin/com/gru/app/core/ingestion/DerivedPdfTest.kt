package com.gru.app.core.ingestion

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.DocumentType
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
