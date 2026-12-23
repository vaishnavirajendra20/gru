package com.gru.app.core.ingestion

import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Concept
import com.gru.app.core.model.ConceptKind
import com.gru.app.core.model.DocumentElement
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.PageBlock

private const val SHORT_LINE = 0.75f
private const val MAX_TERM_WORDS = 5

internal val CAPTION = Regex("""^(figure|fig\.|table|diagram)\s*\d+.*""", RegexOption.IGNORE_CASE)
private val CALLOUT =
    Regex("""^(note|warning|caution|important|tip|key point|remember|example|worked example)\b[^:]{0,20}:.*""", RegexOption.IGNORE_CASE)
private val LIST_ITEM = Regex("""^([•▪‣◦*\-–]|\d{1,2}[.)]|[a-z][.)])\s+.*""")
private val SENTENCE_END = Regex("""[.!?:]["')\]]?$""")
private val KEY_TERMS = Regex("""^key (words|terms)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)

// "X is defined as ...", "X means ..." and "... is called X."
private val DEFINES =
    Regex("""^(?:(?:a|an|the)\s+)?([^.,:;]{2,50}?)\s+(?:is defined as|is known as|means|refers to)\s+\S.*""", RegexOption.IGNORE_CASE)
private val CALLED = Regex(""".*\b(?:is|are) (?:called|known as)\s+(?:(?:a|an|the)\s+)?([^.,:;]{2,40})[.,].*""", RegexOption.IGNORE_CASE)

/** Paragraphs, lists, tables, captions, definitions, callouts and formulas (plan T3.3.2), by rules alone. */
internal object Elements {
    /** [sectionAt] gives the section a line of a page falls under, counting that page's non-empty lines. */
    fun find(
        pages: List<DocumentPage>,
        blocks: Map<Int, List<PageBlock>>,
        headings: List<Heading>,
        sectionAt: (page: Int, line: Int) -> Int?,
    ): List<DocumentElement> {
        val cleaned = TextCleanup.withoutRunningLines(pages)
        return cleaned.flatMapIndexed { n, page ->
            val all = Headings.nonEmpty(pages[n].text)
            val titles = headings.filter { it.page == page.number }.map { Headings.key(it.title) }.toSet()
            Builder(page, all, titles, blocks[page.number].orEmpty(), sectionAt).build()
        }
    }

    fun concepts(elements: List<DocumentElement>): List<Concept> =
        elements.flatMap { element ->
            val text = element.text.replace('\n', ' ')
            val terms = KEY_TERMS.matchEntire(text)?.groupValues?.get(2)
            when {
                element.type == ElementType.FORMULA -> listOf(Concept(ConceptKind.FORMULA, "", text, element.page))
                element.type == ElementType.DEFINITION -> definitions(text, element.page)
                terms != null -> terms.split(',', ';').map { Concept(ConceptKind.KEY_TERM, it.trim().trimEnd('.'), text, element.page) }
                else -> emptyList()
            }
        }

    private fun definitions(
        text: String,
        page: Int,
    ): List<Concept> =
        sentences(text).mapNotNull { sentence ->
            val term = (DEFINES.matchEntire(sentence) ?: CALLED.matchEntire(sentence))?.groupValues?.get(1)?.trim()
            term?.takeIf { it.split(' ').size <= MAX_TERM_WORDS }?.let { Concept(ConceptKind.DEFINITION, it, sentence, page) }
        }

    private fun sentences(text: String) = text.split(Regex("""(?<=[.!?])\s+"""))

    private class Builder(
        private val page: DocumentPage,
        private val allLines: List<String>,
        private val titles: Set<String>,
        private val blocks: List<PageBlock>,
        private val sectionAt: (Int, Int) -> Int?,
    ) {
        private val out = mutableListOf<DocumentElement>()
        private val buffer = mutableListOf<String>()
        private var type = ElementType.PARAGRAPH
        private var section: Int? = null

        private var at = 0
        private var code: MutableList<String>? = null

        fun build(): List<DocumentElement> {
            val width = page.text.lines().maxOfOrNull { it.trim().length } ?: 0
            val tables = blocks.filter { it.type == BlockType.TABLE }
            val rows = tables.flatMap { table -> table.text.lines().map { Headings.key(it) to table } }.toMap()
            val formulas = blocks.filter { it.type == BlockType.FORMULA }.map { Headings.key(it.text) }.toSet()
            val written = mutableSetOf<PageBlock>()
            for (raw in page.text.lines()) {
                val line = raw.trim()
                when {
                    code != null || line.startsWith(FENCE) -> {
                        code = code(code, raw.trimEnd(), at)
                    }

                    line.isEmpty() -> {
                        flush()
                    }

                    else -> {
                        val key = Headings.key(line)
                        val table = rows[key]
                        locate(line)
                        when {
                            key in titles -> {
                                flush()
                            }

                            table != null -> {
                                flush()
                                if (written.add(table)) single(ElementType.TABLE, table.text, at)
                            }

                            key in formulas -> {
                                flush()
                                single(ElementType.FORMULA, line, at)
                            }

                            else -> {
                                add(line, at, width)
                            }
                        }
                    }
                }
            }
            // A fence that never closed still keeps its lines.
            code?.let { single(ElementType.CODE, it.joinToString("\n"), at) }
            flush()
            return out
        }

        /** Running lines were removed from [page], so find the line's place among all of them. */
        private fun locate(line: String) {
            while (at < allLines.size - 1 && allLines[at] != line) at++
        }

        /** Adds a line to the code block, and returns the block while it is still open. */
        private fun code(
            open: MutableList<String>?,
            line: String,
            at: Int,
        ): MutableList<String>? {
            val mark = line.trim().startsWith(FENCE)
            if (open == null) {
                flush()
                return mutableListOf(line)
            }
            open += line
            if (!mark) return open
            single(ElementType.CODE, open.joinToString("\n"), at)
            return null
        }

        private fun add(
            line: String,
            at: Int,
            width: Int,
        ) {
            val starts =
                when {
                    CAPTION.matches(line) -> ElementType.FIGURE_CAPTION
                    CALLOUT.matches(line) -> ElementType.CALLOUT
                    LIST_ITEM.matches(line) -> ElementType.LIST
                    else -> null
                }
            if (starts != null && !(starts == ElementType.LIST && type == ElementType.LIST)) flush()
            if (buffer.isEmpty()) {
                type = starts ?: ElementType.PARAGRAPH
                section = sectionAt(page.number, at)
            }
            buffer += line
            // A sentence that ends well short of the margin ends its paragraph.
            val ended = SENTENCE_END.containsMatchIn(line) && line.length < width * SHORT_LINE
            if (ended || type == ElementType.FIGURE_CAPTION) flush()
        }

        private fun single(
            type: ElementType,
            text: String,
            at: Int,
        ) {
            out += DocumentElement(page.number, type, text, sectionAt(page.number, at))
        }

        private fun flush() {
            if (buffer.isEmpty()) return
            val text = buffer.joinToString("\n")
            val defines = type == ElementType.PARAGRAPH && definitions(text.replace('\n', ' '), page.number).isNotEmpty()
            out += DocumentElement(page.number, if (defines) ElementType.DEFINITION else type, text, section)
            buffer.clear()
            type = ElementType.PARAGRAPH
        }
    }
}
