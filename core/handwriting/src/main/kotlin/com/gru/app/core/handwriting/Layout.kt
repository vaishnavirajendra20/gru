package com.gru.app.core.handwriting

import com.gru.app.core.model.InkEdit
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkTool
import com.gru.app.core.model.PageBox

/** What a part of the page is taken to be. */
enum class SegmentKind { LINE, SIDE_NOTE, DRAWING }

/** Part of a page read on its own: which strokes, where, and in which paragraph. */
data class Segment(
    val kind: SegmentKind,
    /** Numbers into the sheet's strokes. */
    val strokes: Set<Int>,
    val box: PageBox,
    val paragraph: Int = 0,
)

/** The page in reading order. [ambiguous] means the split is a guess the student should look at. */
data class HandwritingLayout(
    val segments: List<Segment>,
    val ambiguous: Boolean = false,
)

// All as multiples of the usual stroke height, so that large and small writing are treated alike.
private const val TALLISH = 0.9f
private const val DRAWING_HEIGHT = 3f
private const val SMALL_STROKE = 0.5f
private const val NEW_LINE = 0.8f
private const val REMEMBERED = 8
private const val COLUMN_GAP = 2.5f
private const val PARAGRAPH_GAP = 1.2f
private const val NEARLY = 0.25f

/** Below this the middle stroke is a dot or a dash, which says nothing about the size of the writing. */
private const val LEAST_HEIGHT = 12f

/** How much of the page a margin note may be wide, as a share of the widest line. */
private const val NOTE_SHARE = 0.4f

private class Placed(
    val index: Int,
    val box: PageBox,
) {
    val height get() = box.bottom - box.top
    val middle get() = (box.top + box.bottom) / 2
}

private fun PageBox.with(other: PageBox) =
    PageBox(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))

private fun around(strokes: List<Placed>) = strokes.map { it.box }.reduce(PageBox::with)

/**
 * Splits the writing on [sheet] into lines, side notes and drawings and puts them in reading order (plan Part 8.4).
 * Highlighter strokes mark writing and are not writing. [chosen] limits it to some of the strokes.
 */
fun layout(
    sheet: InkSheet,
    chosen: Set<Int>? = null,
): HandwritingLayout {
    val all =
        sheet.strokes.indices
            .filter { sheet.strokes[it].tool == InkTool.PEN && (chosen == null || it in chosen) }
            .mapNotNull { i -> InkEdit.bounds(listOf(sheet.strokes[i]))?.let { Placed(i, it) } }
    if (all.isEmpty()) return HandwritingLayout(emptyList())
    val usual = maxOf(all.map { it.height }.sorted()[(all.size * TALLISH).toInt()], LEAST_HEIGHT)
    val (drawings, writing) = all.partition { it.height > usual * DRAWING_HEIGHT }
    var ambiguous = false
    val rows = rows(writing, usual) { ambiguous = true }
    val pieces = rows.map { row -> pieces(row, usual) { ambiguous = true } }
    val segments = ordered(pieces, usual)
    val drawn = drawings.map { Segment(SegmentKind.DRAWING, setOf(it.index), it.box) }
    return HandwritingLayout(segments + drawn, ambiguous)
}

/** Strokes sharing a height. Dots and dashes join the nearest row afterwards, so that they make none of their own. */
private fun rows(
    writing: List<Placed>,
    usual: Float,
    doubt: () -> Unit,
): List<MutableList<Placed>> {
    val (small, big) = writing.partition { it.height < usual * SMALL_STROKE }
    val rows = mutableListOf<MutableList<Placed>>()
    var middle = 0f
    big.sortedBy { it.middle }.forEach { stroke ->
        val away = stroke.middle - middle
        if (rows.isNotEmpty() && away < usual * NEW_LINE) {
            if (away > usual * (NEW_LINE - NEARLY)) doubt()
            rows.last() += stroke
            // The mean of the last strokes, so that a line written uphill stays one line.
            middle += away / minOf(rows.last().size, REMEMBERED)
        } else {
            rows += mutableListOf(stroke)
            middle = stroke.middle
        }
    }
    small.forEach { dot ->
        val middle = dot.middle
        val nearest =
            rows.minByOrNull { row ->
                val box = around(row)
                maxOf(box.top - middle, middle - box.bottom, 0f)
            }
        if (nearest == null) rows += mutableListOf(dot) else nearest += dot
    }
    return rows.sortedBy { around(it).top }
}

/** A row cut where there is a wide space across it. */
private fun pieces(
    row: List<Placed>,
    usual: Float,
    doubt: () -> Unit,
): List<List<Placed>> {
    val out = mutableListOf<MutableList<Placed>>()
    var reached = Float.NEGATIVE_INFINITY
    row.sortedBy { it.box.left }.forEach { stroke ->
        val gap = stroke.box.left - reached
        if (out.isNotEmpty() && gap > usual * (COLUMN_GAP - NEARLY) && gap < usual * (COLUMN_GAP + NEARLY)) doubt()
        if (gap > usual * COLUMN_GAP) out += mutableListOf<Placed>()
        out.last() += stroke
        reached = maxOf(reached, stroke.box.right)
    }
    return out
}

/**
 * Columns are read one after the other; a narrow piece beside a wide one is a side note, read after it. Paragraphs are
 * set apart by more than the usual space between lines.
 */
private fun ordered(
    rows: List<List<List<Placed>>>,
    usual: Float,
): List<Segment> {
    val split = rows.filter { it.size > 1 }
    val columns = split.size > 1 && split.size * 2 >= rows.size && split.all { it.size == 2 } && evenWidths(split)
    val order =
        if (columns) {
            val start = split.minOf { around(it[1]).left }
            val (right, left) = rows.flatten().partition { around(it).left >= start - usual }
            (left + right).map { it to SegmentKind.LINE }
        } else {
            rows.flatMap { row ->
                val widest = row.maxOf { around(it).right - around(it).left }
                row
                    .map { piece ->
                        val width = around(piece).right - around(piece).left
                        piece to if (width < widest * NOTE_SHARE) SegmentKind.SIDE_NOTE else SegmentKind.LINE
                    }.sortedBy { it.second }
            }
        }
    var paragraph = 0
    var bottom: Float? = null
    return order.map { (piece, kind) ->
        val box = around(piece)
        val last = bottom
        if (kind == SegmentKind.LINE) {
            if (last != null && (box.top - last > usual * PARAGRAPH_GAP || box.top < last - usual * COLUMN_GAP)) paragraph++
            bottom = box.bottom
        }
        Segment(kind, piece.map { it.index }.toSet(), box, paragraph)
    }
}

/** Both sides of most split rows are of a like size, as two columns are and a note in the margin is not. */
private fun evenWidths(rows: List<List<List<Placed>>>): Boolean {
    val even =
        rows.count { row ->
            val (first, second) = row.map { around(it).right - around(it).left }
            minOf(first, second) > maxOf(first, second) * NOTE_SHARE
        }
    return even * 2 > rows.size
}
