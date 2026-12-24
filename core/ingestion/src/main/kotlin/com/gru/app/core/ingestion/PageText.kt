package com.gru.app.core.ingestion

import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.PageBox
import kotlin.math.abs

/** Stands for a space or line break that is not printed: it has no place on the page. */
val NO_BOX = PageBox(0f, 0f, 0f, 0f)

// How far outside a character, in fractions of the page, a touch still picks it.
private const val REACH = 0.02f

// How much of the text around some words is kept to find them again.
private const val AROUND = 32

// How far to each side of some words the text given with a request about them reaches, in characters.
private const val SURROUNDING = 400

/**
 * The characters of one page and where each is printed, for selecting and finding (plan T4.3.2, T4.3.3). PDF text,
 * documents drawn as PDF and recognised scans all become this, so selection works the same on all of them.
 */
class PageText(
    private val chars: List<PageChar>,
) {
    val isEmpty: Boolean get() = chars.all { it.box == NO_BOX }

    /** All of the page's words, for a screen reader. */
    val words: String get() = text(chars.indices)

    /** The character at a point of the page, or the nearest on the same line; null away from any text. */
    fun indexAt(
        x: Float,
        y: Float,
    ): Int? {
        var best: Int? = null
        var distance = Float.MAX_VALUE
        chars.forEachIndexed { i, char ->
            val box = char.box
            if (box == NO_BOX || char.text.isBlank()) return@forEachIndexed
            val across = maxOf(box.left - x, x - box.right, 0f)
            val down = maxOf(box.top - y, y - box.bottom, 0f)
            // Lines are close together, so missing a line counts for more than missing a letter.
            val far = across + down * LINE_WEIGHT + abs((box.top + box.bottom) / 2 - y) * TIE
            if (across <= REACH && down <= REACH && far < distance) {
                best = i
                distance = far
            }
        }
        return best
    }

    /** The word around [index]. */
    fun wordAt(index: Int): IntRange {
        var start = index
        var end = index
        while (start > 0 && !chars[start - 1].text.isBlank()) start--
        while (end < chars.lastIndex && !chars[end + 1].text.isBlank()) end++
        return start..end
    }

    /** Whole words from the word at [anchor] to the word at [focus], whichever comes first. */
    fun between(
        anchor: Int,
        focus: Int,
    ): IntRange {
        val first = wordAt(minOf(anchor, focus))
        val last = wordAt(maxOf(anchor, focus))
        return first.first..last.last
    }

    fun text(range: IntRange): String =
        chars
            .slice(range)
            .joinToString("") { it.text }
            .trim()

    /** [range] with whole words of the page text on both sides of it, for a request about those words. */
    fun surrounding(range: IntRange): String {
        val from = wordAt((range.first - SURROUNDING).coerceAtLeast(0)).first
        val to = wordAt((range.last + SURROUNDING).coerceAtMost(chars.lastIndex)).last
        return text(from..to)
    }

    /** How many times the text of [range] is printed earlier on the page, so that the right one is found again. */
    fun occurrence(range: IntRange): Int {
        fun plain(part: List<PageChar>) = part.joinToString("") { it.text }.filterNot(Char::isWhitespace)
        val before = plain(chars.subList(0, range.first)).length
        val wanted = plain(chars.slice(range))
        val all = plain(chars)
        return generateSequence(all.indexOf(wanted)) { all.indexOf(wanted, it + 1) }
            .takeWhile { it in 0 until before }
            .count()
    }

    /** The characters just before [range], without spaces and in lower case. */
    fun before(range: IntRange): String = plain(chars.subList(0, range.first)).takeLast(AROUND)

    /** The characters just after [range], without spaces and in lower case. */
    fun after(range: IntRange): String = plain(chars.subList(range.last + 1, chars.size)).take(AROUND)

    private fun plain(part: List<PageChar>) =
        part
            .joinToString("") { it.text }
            .filterNot(Char::isWhitespace)
            .lowercase()

    /** One box for each printed line of [range]. */
    fun boxes(range: IntRange): List<PageBox> =
        PassageMatch.lines(chars.slice(range).filter { it.box != NO_BOX && !it.text.isBlank() }.map { it.box })

    /** Every place [query] is printed, in reading order. Case, and how spaces are printed, do not matter. */
    fun find(query: String): List<IntRange> {
        val text = StringBuilder()
        val owner = mutableListOf<Int>()
        chars.forEachIndexed { i, char ->
            char.text.forEach {
                TextMatches.append(text, it)
                while (owner.size < text.length) owner += i
            }
        }
        return TextMatches.of(text.toString(), query).map { owner[it.first]..owner[it.last] }
    }

    companion object {
        private const val LINE_WEIGHT = 4f
        private const val TIE = 0.1f

        /**
         * Recognised lines carry no place for each letter, so each gets a share of its line's width by how wide
         * such a letter is usually printed.
         */
        fun ofLines(lines: List<PageBlock>): PageText =
            PageText(
                lines.flatMap { line ->
                    val each = (line.right - line.left) / line.text.sumOf(::share).coerceAtLeast(1)
                    var used = 0
                    line.text.map { c ->
                        val left = line.left + each * used
                        used += share(c)
                        PageChar(c.toString(), PageBox(left, line.top, line.left + each * used, line.bottom))
                    } + PageChar("\n", NO_BOX)
                },
            )

        // Rough widths of a proportional font, in quarters of a usual lower-case letter.
        private fun share(c: Char): Int =
            when {
                c in "ijlI.,:;'!|" -> NARROW
                c in "ftr ()[]-" -> SLIM
                c in "mwMW%@" -> WIDE
                c.isUpperCase() -> CAPITAL
                else -> LETTER
            }

        private const val NARROW = 2
        private const val SLIM = 3
        private const val LETTER = 4
        private const val CAPITAL = 5
        private const val WIDE = 6
    }
}
