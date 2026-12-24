package com.gru.app.feature.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.model.Document
import com.gru.app.core.model.PageBox
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

private const val WIDTH = 595
private const val HEIGHT = 842

/** The boxes saved for a highlight are over the word as drawn, at any width of the page and in zoomed tiles. */
class AnnotationPlaceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "place.pdf")

    private fun draw() {
        val pdf = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f }
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, 1).create())
        // One word alone, so that the only dark pixels are its own.
        page.canvas.drawText("mitochondrion", 150f, 300f, paint)
        pdf.finishPage(page)
        file.outputStream().use(pdf::writeTo)
        pdf.close()
    }

    /** The smallest box around the dark pixels of [bitmap], a part of a page [pageWidth] wide starting at [left], [top]. */
    private fun ink(
        bitmap: Bitmap,
        pageWidth: Int,
        left: Int = 0,
        top: Int = 0,
    ): PageBox {
        val pageHeight = pageWidth * HEIGHT.toFloat() / WIDTH
        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = 0
        var maxY = 0
        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                if (Color.red(bitmap.getPixel(x, y)) < 128) {
                    minX = minOf(minX, x)
                    minY = minOf(minY, y)
                    maxX = maxOf(maxX, x)
                    maxY = maxOf(maxY, y)
                }
            }
        }
        return PageBox(
            (left + minX) / pageWidth.toFloat(),
            (top + minY) / pageHeight,
            (left + maxX) / pageWidth.toFloat(),
            (top + maxY) / pageHeight,
        )
    }

    private fun assertCovers(
        box: PageBox,
        ink: PageBox,
    ) {
        val slack = 0.006f
        val says = "box $box, ink $ink"
        assertTrue(says, ink.left >= box.left - slack && ink.right <= box.right + slack)
        assertTrue(says, ink.top >= box.top - slack && ink.bottom <= box.bottom + slack)
        // Not merely large: the box is about the size of the word.
        assertTrue(says, box.right - box.left < (ink.right - ink.left) * 1.15f)
    }

    private fun hash() = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).toList()

    @Test
    fun theBoxOfAWordIsOverItAtEveryWidthAndTheFileIsUntouched() =
        runBlocking {
            // Sets up the PDF reader, as the app does when it starts.
            PdfBoxTextExtractor(context)
            draw()
            val before = hash()
            val pages = ReaderPages(DocumentStore.open(context))
            pages.open(Document("place", "place", "hash", file.length(), 1), file)
            val text = pages.text(1)
            val box = text.boxes(text.find("mitochondrion").single()).single()
            listOf(400, 1080, 1600).forEach { width -> assertCovers(box, ink(pages.picture(0, width)!!, width)) }
            // Zoomed five times, the square of the page that holds the word.
            val wide = WIDTH * 5
            val column = (box.left * wide).toInt() / TILE
            val row = (box.top * HEIGHT * 5).toInt() / TILE
            val part = ink(pages.tile(Tile(0, wide, column, row))!!, wide, column * TILE, row * TILE)
            assertTrue("tile ink $part in $box", part.left >= box.left - 0.006f && part.top >= box.top - 0.006f)
            assertTrue("tile ink $part in $box", part.bottom <= box.bottom + 0.006f)
            pages.close()
            assertEquals(before, hash())
        }
}
