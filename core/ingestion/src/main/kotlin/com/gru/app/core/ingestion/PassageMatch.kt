package com.gru.app.core.ingestion

import java.text.Normalizer

/** A rectangle on a page, each side as a fraction of the page's width or height, from the top left. */
data class PageBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** One character of a page's text and where it is printed. */
data class PageChar(
    val text: String,
    val box: PageBox,
)

/** Finds a passage among the characters of its page, so the reader can mark it (plan Part 2.15). */
object PassageMatch {
    /**
     * One box for each printed line of [passage]; empty when it is not on the page. Spaces and line breaks are
     * ignored, because a chunk does not keep them as printed.
     */
    fun boxes(
        page: List<PageChar>,
        passage: String,
    ): List<PageBox> {
        val text = StringBuilder()
        val owner = mutableListOf<PageBox>()
        for (char in page) {
            val plain = plain(char.text)
            text.append(plain)
            repeat(plain.length) { owner += char.box }
        }
        val wanted = plain(passage)
        val start = if (wanted.isEmpty()) -1 else text.indexOf(wanted)
        return if (start < 0) emptyList() else lines(owner.subList(start, start + wanted.length))
    }

    /** Ligatures and other compatibility forms become plain letters on both sides. */
    private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC).filterNot(Char::isWhitespace)

    private fun lines(boxes: List<PageBox>): List<PageBox> {
        val lines = mutableListOf<PageBox>()
        for (box in boxes) {
            val line = lines.lastOrNull()
            val middle = (box.top + box.bottom) / 2
            if (line != null && middle > line.top && middle < line.bottom) {
                lines[lines.lastIndex] =
                    PageBox(
                        minOf(line.left, box.left),
                        minOf(line.top, box.top),
                        maxOf(line.right, box.right),
                        maxOf(line.bottom, box.bottom),
                    )
            } else {
                lines += box
            }
        }
        return lines
    }
}
