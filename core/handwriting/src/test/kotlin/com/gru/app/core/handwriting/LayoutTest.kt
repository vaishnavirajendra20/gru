package com.gru.app.core.handwriting

import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import org.junit.Assert.assertEquals
import org.junit.Test

/** A "word": upright strokes 40 high, one every 20 units. */
private fun word(
    x: Float,
    y: Float,
    letters: Int = 5,
) = List(letters) { stroke(x + it * 20f, y, x + it * 20f + 12f, y + 40f) }

private fun stroke(
    x: Float,
    y: Float,
    toX: Float,
    toY: Float,
) = InkStroke(InkTool.PEN, -1, 3f, listOf(InkPoint(x, y), InkPoint(toX, toY)))

class LayoutTest {
    private fun read(strokes: List<InkStroke>) = layout(InkSheet(strokes))

    @Test
    fun linesAreReadTopToBottomAndSetApartIntoParagraphs() {
        val found = read(word(20f, 300f) + word(20f, 100f) + word(20f, 160f) + word(140f, 160f))
        assertEquals(listOf(SegmentKind.LINE, SegmentKind.LINE, SegmentKind.LINE), found.segments.map { it.kind })
        assertEquals(listOf(100f, 160f, 300f), found.segments.map { it.box.top })
        assertEquals(listOf(0, 0, 1), found.segments.map { it.paragraph })
        assertEquals(10, found.segments[1].strokes.size)
    }

    @Test
    fun aDotJoinsItsLineAndAHighlighterIsNotWriting() {
        val dot = stroke(30f, 88f, 31f, 90f)
        val mark = stroke(0f, 120f, 600f, 120f).copy(tool = InkTool.HIGHLIGHTER)
        val found = read(word(20f, 100f) + dot + mark)
        assertEquals(1, found.segments.size)
        assertEquals(6, found.segments[0].strokes.size)
    }

    @Test
    fun twoColumnsAreReadOneAfterTheOther() {
        val rows = listOf(100f, 160f, 220f)
        val found = read(rows.flatMap { word(20f, it, 10) + word(600f, it, 10) })
        assertEquals(listOf(20f, 20f, 20f, 600f, 600f, 600f), found.segments.map { it.box.left })
    }

    @Test
    fun aShortPieceBesideTheTextIsASideNoteAndABigShapeADrawing() {
        val found = read(word(20f, 100f, 15) + word(700f, 100f, 3) + stroke(100f, 300f, 400f, 600f) + word(20f, 160f, 15))
        assertEquals(
            listOf(SegmentKind.LINE, SegmentKind.SIDE_NOTE, SegmentKind.LINE, SegmentKind.DRAWING),
            found.segments.map { it.kind },
        )
    }
}
