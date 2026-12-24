package com.gru.app.core.ingestion

import com.gru.app.core.model.BlockType
import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.PageBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class PageTextTest {
    // Two lines of ten characters each.
    private val page =
        PageText.ofLines(
            listOf(
                line("The cell a", 0.1f, 0.10f, 0.6f, 0.12f),
                line("cell wall.", 0.1f, 0.20f, 0.6f, 0.22f),
            ),
        )

    private fun line(
        text: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) = PageBlock(BlockType.LINE, text, left, top, right, bottom)

    @Test
    fun aTouchPicksTheWordUnderItAndNothingInTheMargin() {
        val at = page.indexAt(0.32f, 0.11f)!!
        assertEquals("cell", page.text(page.wordAt(at)))
        assertNull(page.indexAt(0.9f, 0.5f))
    }

    @Test
    fun draggingTakesWholeWordsAcrossLinesEitherWay() {
        val from = page.indexAt(0.32f, 0.11f)!!
        val to = page.indexAt(0.42f, 0.21f)!!
        assertEquals("cell a\ncell wall.", page.text(page.between(to, from)))
        assertEquals(2, page.boxes(page.between(from, to)).size)
    }

    @Test
    fun aBoxCoversExactlyTheChosenLetters() {
        val box = page.boxes(page.wordAt(page.indexAt(0.32f, 0.11f)!!)).single()
        // "The " takes 16 of the line's 35 shares of width, and "The cell" 28.
        assertEquals(0.1f + 0.5f * 16 / 35, box.left, 0.001f)
        assertEquals(0.5f, box.right, 0.001f)
    }

    @Test
    fun narrowLettersTakeLessOfTheirLineThanWideOnes() {
        val uneven = PageText.ofLines(listOf(line("ill mmm", 0f, 0.1f, 1f, 0.12f)))
        val narrow = uneven.boxes(0..2).single()
        val wide = uneven.boxes(4..6).single()
        assertEquals(3f, (wide.right - wide.left) / (narrow.right - narrow.left), 0.001f)
    }

    @Test
    fun findingIgnoresCaseAndLineBreaksAndKeepsTheOrder() {
        assertEquals(listOf("cell", "cell"), page.find("CELL").map(page::text))
        assertEquals("a\ncell", page.text(page.find("a cell").single()))
        assertEquals(emptyList<IntRange>(), page.find("nucleus"))
        assertEquals(1, page.occurrence(page.find("cell")[1]))
    }

    @Test
    fun aSelectionIsFoundAgainInTheStoredText() {
        val stored = "The cell a\ncell wall."
        assertEquals(11..14, TextMatches.locate(stored, "cell", 1))
        assertEquals(9..14, TextMatches.locate(stored, "acell"))
        assertNull(TextMatches.locate(stored, "cell", 2))
        assertEquals(2, TextMatches.count(stored, "Cell"))
    }

    @Test
    fun aBoxFoundOnAStraightenedCopyIsPutBackOnThePage() {
        val width = 1000.0
        val height = 1400.0
        val degrees = 4.0
        val c = cos(Math.toRadians(degrees))
        val s = sin(Math.toRadians(degrees))
        val wide = width * c + height * s
        val high = width * s + height * c

        // Where a point of the page lands on the copy, turned clockwise about the middle.
        fun turned(
            x: Double,
            y: Double,
        ): Pair<Double, Double> {
            val dx = x - width / 2
            val dy = y - height / 2
            return dx * c - dy * s + wide / 2 to dx * s + dy * c + high / 2
        }
        val (x, y) = turned(200.0, 300.0)
        val onCopy =
            PageBox(
                ((x - 50) / wide).toFloat(),
                ((y - 10) / high).toFloat(),
                ((x + 50) / wide).toFloat(),
                ((y + 10) / high).toFloat(),
            )
        val back = Straighten.undo(onCopy, wide.toInt(), high.toInt(), degrees.toFloat())
        assertEquals(200 / width, ((back.left + back.right) / 2).toDouble(), 0.002)
        assertEquals(300 / height, ((back.top + back.bottom) / 2).toDouble(), 0.002)
    }
}
