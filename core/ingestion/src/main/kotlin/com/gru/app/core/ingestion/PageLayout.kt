package com.gru.app.core.ingestion

import com.gru.app.core.model.BlockType
import com.gru.app.core.model.PageBlock
import kotlin.math.abs

/** A run of text on a page. The box is in fractions of the page, from the top left. */
data class TextLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float = 1f,
)

/** One character of a PDF page, in the same fractions. */
data class Glyph(
    val char: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class Layout(
    val text: String,
    val blocks: List<PageBlock>,
)

private const val MIN_TABLE_ROWS = 3
private const val ALIGNED = 0.03f
private const val SHORT_CELL = 25
private const val MIDDLE = 0.5f
private const val OVER_MIDDLE = 0.05f
private const val MIN_COLUMN_LINES = 3
private const val MATHS = "=≤≥≠≈√∫∑∏π±×÷^"
private const val MAX_WORDS_IN_FORMULA = 3
private const val LONG_WORD = 4
private const val WORD_GAP = 0.25f
private const val CELL_GAP = 1.5f

/**
 * Reading order, tables and formulas from where the text sits (plan T3.2.2, T3.2.5, T3.2.6). These are estimates:
 * two columns are read one after the other, a table is rows of short cells that line up, a formula is a line with
 * maths signs and hardly any words.
 */
object PageLayout {
    fun analyse(lines: List<TextLine>): Layout {
        val rows = rows(lines)
        val tables = tables(rows)
        val text = StringBuilder()
        val blocks = mutableListOf<PageBlock>()
        var plain = mutableListOf<TextLine>()

        fun flush() {
            ordered(plain).forEach { row -> text.appendLine(row.joinToString(" ") { it.text }) }
            plain = mutableListOf()
        }
        var i = 0
        while (i < rows.size) {
            val end = tables[i]
            if (end == null) {
                plain.addAll(rows[i])
                i++
            } else {
                flush()
                val table = rows.subList(i, end)
                table.forEach { row -> text.appendLine(row.joinToString(" ") { it.text }) }
                blocks += block(BlockType.TABLE, table.flatten(), table.joinToString("\n") { row -> row.joinToString("\t") { it.text } })
                i = end
            }
        }
        flush()
        val inTables = blocks.toList()
        lines
            .filter { line -> isFormula(line.text) && inTables.none { line.top >= it.top && line.bottom <= it.bottom } }
            .forEach { blocks += block(BlockType.FORMULA, listOf(it), it.text) }
        return Layout(text.toString().trim(), blocks)
    }

    /** The lines in the order they are read, tables aside. */
    fun readingOrder(lines: List<TextLine>): List<TextLine> = ordered(lines).flatten()

    /** Joins the characters of a PDF page into runs, split where the gap is wider than words are apart. */
    fun lines(glyphs: List<Glyph>): List<TextLine> {
        val rows = mutableListOf<MutableList<Glyph>>()
        for (glyph in glyphs.filter { it.char.isNotBlank() }.sortedBy { it.top + it.bottom }) {
            val row = rows.lastOrNull()
            val last = row?.last()
            if (last != null && (glyph.top + glyph.bottom) / 2 < last.bottom) row.add(glyph) else rows.add(mutableListOf(glyph))
        }
        return rows.flatMap { row ->
            val out = mutableListOf<TextLine>()
            val text = StringBuilder()
            var start = 0f
            var previous: Glyph? = null

            fun cut() {
                val end = previous ?: return
                out += TextLine(text.toString(), start, row.minOf { it.top }, end.right, row.maxOf { it.bottom })
                text.clear()
            }
            for (glyph in row.sortedBy { it.left }) {
                val before = previous
                val height = glyph.bottom - glyph.top
                if (before == null || glyph.left - before.right > height * CELL_GAP) {
                    cut()
                    start = glyph.left
                } else if (glyph.left - before.right > height * WORD_GAP) {
                    text.append(' ')
                }
                text.append(glyph.char)
                previous = glyph
            }
            cut()
            out
        }
    }

    /** Lines that share a height, left to right; rows top to bottom. */
    private fun rows(lines: List<TextLine>): List<List<TextLine>> {
        val rows = mutableListOf<MutableList<TextLine>>()
        for (line in lines.sortedBy { it.top + it.bottom }) {
            val first = rows.lastOrNull()?.first()
            if (first != null && (line.top + line.bottom) / 2 < first.bottom) rows.last().add(line) else rows.add(mutableListOf(line))
        }
        return rows.map { row -> row.sortedBy { it.left } }
    }

    /** For each row that starts a table, the row after its last. */
    private fun tables(rows: List<List<TextLine>>): Map<Int, Int> {
        val found = mutableMapOf<Int, Int>()
        var i = 0
        while (i < rows.size) {
            var end = i + 1
            while (end < rows.size && sameColumns(rows[i], rows[end])) end++
            val cells =
                rows
                    .subList(i, end)
                    .flatten()
                    .map { it.text.length }
                    .sorted()
            if (rows[i].size >= 2 && end - i >= MIN_TABLE_ROWS && cells[cells.size / 2] <= SHORT_CELL) {
                found[i] = end
                i = end
            } else {
                i++
            }
        }
        return found
    }

    private fun sameColumns(
        a: List<TextLine>,
        b: List<TextLine>,
    ) = a.size >= 2 && a.size == b.size && a.indices.all { abs(a[it].left - b[it].left) <= ALIGNED }

    /** Text outside tables. Lines across the middle of the page end a pair of columns. */
    private fun ordered(lines: List<TextLine>): List<List<TextLine>> {
        val out = mutableListOf<List<TextLine>>()
        var band = mutableListOf<TextLine>()

        fun flush() {
            val (left, right) = band.partition { (it.left + it.right) / 2 < MIDDLE }
            val columns = if (left.size >= MIN_COLUMN_LINES && right.size >= MIN_COLUMN_LINES) listOf(left, right) else listOf(band)
            columns.forEach { column -> out.addAll(rows(column)) }
            band = mutableListOf()
        }
        for (line in lines.sortedBy { it.top }) {
            if (line.left < MIDDLE - OVER_MIDDLE && line.right > MIDDLE + OVER_MIDDLE) {
                flush()
                out.add(listOf(line))
            } else {
                band.add(line)
            }
        }
        flush()
        return out
    }

    /** A line that is mostly maths. */
    internal fun isFormula(text: String): Boolean =
        text.any { it in MATHS } &&
            text.split(' ').count { word -> word.length >= LONG_WORD && word.all(Char::isLetter) } <= MAX_WORDS_IN_FORMULA

    private fun block(
        type: BlockType,
        lines: List<TextLine>,
        text: String,
    ) = PageBlock(type, text, lines.minOf { it.left }, lines.minOf { it.top }, lines.maxOf { it.right }, lines.maxOf { it.bottom })
}
