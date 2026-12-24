package com.gru.app.feature.reader

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.Document
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val TAG = "GruReader"
private const val PAGES = 300
private const val SCREEN = 1600

// Plan Q7: a jump shows its page within this.
private const val NAVIGATION_MS = 200L
private const val MOST_MEMORY_KB = 120 * 1024

/** A long document, jumped around in and zoomed: how long a page takes and how much memory stays in use. */
class ReaderPagesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "long.pdf")

    private fun draw() {
        val pdf = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
        repeat(PAGES) { number ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, number + 1).create())
            repeat(48) {
                page.canvas.drawText("Page ${number + 1} line $it: the quick brown fox jumps over the lazy dog.", 48f, 60f + it * 16, paint)
            }
            pdf.finishPage(page)
        }
        file.outputStream().use(pdf::writeTo)
        pdf.close()
    }

    private fun usedKb(): Long {
        Runtime.getRuntime().gc()
        val info = Debug.MemoryInfo().also(Debug::getMemoryInfo)
        return info.totalPss.toLong()
    }

    @Test
    fun jumpsAreQuickAndMemoryStaysBounded() =
        runBlocking {
            draw()
            val pages = ReaderPages(DocumentStore.open(context))
            pages.open(Document("long", "long", "hash", file.length(), 1), file)
            assertEquals(PAGES, pages.count)
            val before = usedKb()
            val times =
                (0 until PAGES step 3)
                    .map { index ->
                        val start = SystemClock.elapsedRealtime()
                        assertNotNull(pages.picture(index, SCREEN))
                        SystemClock.elapsedRealtime() - start
                    }.sorted()
            (0 until 40).forEach { assertNotNull(pages.tile(Tile(it, SCREEN * 5, it % 4, it % 6))) }
            val grown = usedKb() - before
            val slow = times[times.size * 95 / 100]
            Log.i(TAG, "pages=$PAGES width=$SCREEN p50=${times[times.size / 2]}ms p95=${slow}ms max=${times.last()}ms grown=${grown}KB")
            assertTrue("p95 ${slow}ms", slow <= NAVIGATION_MS)
            assertTrue("grew ${grown}KB", grown < MOST_MEMORY_KB)
            pages.close()
        }
}
