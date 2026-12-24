package com.gru.app.core.ingestion

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

private const val WIDTH = 600
private const val HEIGHT = 800
private const val SIZE = 20f
private const val LEFT = 60f

/** Selection against a PDF whose words were drawn at known places (plan Part 4.3, coordinate accuracy). */
class SelectionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "selection.pdf")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = SIZE }
    private val lines = listOf("Force equals mass times acceleration", "The mass is measured in kilograms")

    @Before
    fun draw() {
        PdfBoxTextExtractor(context) // sets PdfBox up
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, 1).create())
        lines.forEachIndexed { i, line -> page.canvas.drawText(line, LEFT, baseline(i), paint) }
        pdf.finishPage(page)
        file.outputStream().use(pdf::writeTo)
        pdf.close()
    }

    private fun baseline(line: Int) = 100f + line * 100f

    @Test
    fun everyWordIsPickedByTouchingItAndItsBoxIsWhereItWasDrawn() {
        val text = PageText(PdfPassageLocator.chars(file, 1))
        lines.forEachIndexed { i, line ->
            var at = 0
            line.split(' ').forEach { word ->
                val start = line.indexOf(word, at)
                at = start + word.length
                val left = (LEFT + paint.measureText(line, 0, start)) / WIDTH
                val right = (LEFT + paint.measureText(line, 0, at)) / WIDTH
                val picked = text.indexAt((left + right) / 2, (baseline(i) - SIZE / 4) / HEIGHT)
                assertTrue("nothing at $word", picked != null)
                val range = text.wordAt(picked!!)
                assertEquals(word, text.text(range))
                val box = text.boxes(range).single()
                assertEquals("left of $word", left, box.left, TOLERANCE)
                assertEquals("right of $word", right, box.right, TOLERANCE)
                assertTrue("top of $word", box.top < (baseline(i) - SIZE / 2) / HEIGHT)
                assertTrue("bottom of $word", box.bottom >= baseline(i) / HEIGHT - TOLERANCE)
                assertTrue("height of $word", box.bottom - box.top < 2 * SIZE / HEIGHT)
            }
        }
        assertEquals(2, text.find("mass").size)
    }

    @Test
    fun aTileIsThatPartOfThePageAtThatSize() {
        val pages = PdfPages.open(file)!!
        val whole = pages.render(0, WIDTH * 2)!!
        val tile = pages.tile(0, WIDTH * 2, 0, 0, 512)!!
        var different = 0
        for (x in 0 until tile.width) {
            for (y in 0 until tile.height) if (tile.getPixel(x, y) != whole.getPixel(x, y)) different++
        }
        assertTrue("$different pixels differ", different < tile.width * tile.height / 1000)
        val edge = pages.tile(0, WIDTH * 2, 1024, 1536, 512)!!
        assertEquals(WIDTH * 2 - 1024 to HEIGHT * 2 - 1536, edge.width to edge.height)
        pages.close()
    }

    private companion object {
        // About four points on a 600 point page.
        const val TOLERANCE = 0.007f
    }
}
