package com.gru.app.core.ingestion

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage

// Longer chunks mix topics, and their vectors stop resembling a short question about any one of them (D-031).
private const val MAX_CHARS = 500
private const val MAX_HEADING = 70
private const val MAX_HEADING_WORDS = 9
private const val MIN_CAPITALS = 4

// A title does not stop on one of these; a sentence that wrapped often does.
private val DANGLING = setOf("a", "an", "and", "as", "at", "by", "for", "from", "in", "is", "of", "on", "or", "the", "to", "with")

private val NUMBERED = Regex("""^((chapter|unit|section)\s+\d+\b.*|\d+(\.\d+)+\.?\s+\p{Lu}.*)$""", RegexOption.IGNORE_CASE)
private val MARKDOWN = Regex("""^#{1,6} """)
private val SENTENCE_END = Regex("""[.!?:]["')\]]?$""")

/**
 * The minimal chunking of plan Part 2.12: a chunk never crosses a page, starts at each detected heading and is cut
 * between sentences or lines when it grows too long. Heading detection is a guess from the line alone (PDF text
 * carries no structure here); layout-aware parsing is Part 3.x.
 */
object Chunker {
    fun chunk(pages: List<DocumentPage>): List<DocumentChunk> {
        val builder = Builder()
        TextCleanup.withoutRunningLines(pages).forEach(builder::add)
        return builder.chunks
    }

    /** Carries the heading from one page to the next. */
    private class Builder {
        val chunks = mutableListOf<DocumentChunk>()
        private var heading: String? = null
        private val buffer = StringBuilder()

        fun add(page: DocumentPage) {
            var previous = ""
            for (line in page.text
                .lines()
                .map(String::trim)
                .filter(String::isNotEmpty)) {
                if (isHeading(line, previous)) {
                    flush(page)
                    heading = line.trimStart('#', ' ')
                } else {
                    append(page, line)
                }
                previous = line
            }
            flush(page)
        }

        private fun append(
            page: DocumentPage,
            line: String,
        ) {
            for (piece in split(line)) {
                if (buffer.length + piece.length > MAX_CHARS) flush(page)
                buffer.append(piece).append('\n')
            }
        }

        private fun flush(page: DocumentPage) {
            val text = buffer.toString().trim()
            if (text.isNotEmpty()) chunks += DocumentChunk(page.documentId, page.number, chunks.size, heading, text)
            buffer.clear()
        }
    }

    private fun isHeading(
        line: String,
        previous: String,
    ): Boolean = MARKDOWN.containsMatchIn(line) || looksLikeTitle(line, previous)

    /** A heading in text that carries no styles, judged from the line and the one before. */
    fun looksLikeTitle(
        line: String,
        previous: String,
    ): Boolean =
        line.length <= MAX_HEADING &&
            !SENTENCE_END.containsMatchIn(line) &&
            (NUMBERED.matches(line) || isCapitals(line) || isShortTitle(line, previous))

    private fun isCapitals(line: String): Boolean {
        val letters = line.filter(Char::isLetter)
        return letters.length >= MIN_CAPITALS && letters.all(Char::isUpperCase)
    }

    /** A short title on its own, not the tail of a sentence that wrapped. */
    private fun isShortTitle(
        line: String,
        previous: String,
    ): Boolean {
        val words = line.split(' ')
        return (previous.isEmpty() || SENTENCE_END.containsMatchIn(previous)) &&
            line.first().isUpperCase() &&
            line.none { it in "=,;" } &&
            words.size <= MAX_HEADING_WORDS &&
            words.last().lowercase() !in DANGLING
    }

    /** Cuts a line longer than a chunk at sentence ends, then at spaces. */
    private fun split(line: String): List<String> {
        val pieces = mutableListOf<String>()
        var rest = line
        while (rest.length > MAX_CHARS) {
            val window = rest.substring(0, MAX_CHARS)
            val sentence = maxOf(window.lastIndexOf(". "), window.lastIndexOf("? "), window.lastIndexOf("! "))
            val cut =
                when {
                    sentence > MAX_CHARS / 2 -> sentence + 1
                    window.lastIndexOf(' ') > 0 -> window.lastIndexOf(' ')
                    else -> MAX_CHARS
                }
            pieces += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) pieces += rest
        return pieces
    }
}
