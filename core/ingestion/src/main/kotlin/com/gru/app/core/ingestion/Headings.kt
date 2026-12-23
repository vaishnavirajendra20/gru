package com.gru.app.core.ingestion

import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.HeadingSource
import com.gru.app.core.model.PageBlock
import kotlin.math.roundToInt

/** A heading before it has its place in the tree. [line] is its index among the non-empty lines of its page. */
internal data class Heading(
    val level: Int,
    val title: String,
    val page: Int,
    val line: Int,
    val source: HeadingSource,
)

private const val BIGGER = 1.15f
private const val MAX_HEADING = 80
private const val MAX_WORDS = 12
private const val MIN_CONTENTS_LINES = 3
private const val MAX_LEVEL = 6

private const val MAX_TITLE = 70
private const val MAX_TITLE_WORDS = 9
private const val MIN_CAPITALS = 4
internal const val FENCE = "```"

// A title does not stop on one of these; a sentence that wrapped often does.
private val DANGLING = setOf("a", "an", "and", "as", "at", "by", "for", "from", "in", "is", "of", "on", "or", "the", "to", "with")
private val SENTENCE_END = Regex("""[.!?:]["')\]]?$""")
private val MARKDOWN = Regex("""^(#{1,6})\s+(.*)$""")
private val CHAPTER = Regex("""^(chapter|unit|part)\s+(\d+|[ivxlc]+)\b.*""", RegexOption.IGNORE_CASE)
private val SECTION_WORD = Regex("""^(section|lesson|topic)\s+\d+\b.*""", RegexOption.IGNORE_CASE)
private val NUMBERED = Regex("""^(\d{1,2}(?:\.\d{1,2})+)\.?\s+\p{Lu}.*""")
private val CONTENTS_TITLE = Regex("""^(table of )?contents$""", RegexOption.IGNORE_CASE)
private val CONTENTS_LINE = Regex("""^(.*?\p{L}.*?)(?:\s*[.·…]{2,}\s*|\s+)(\d{1,4})$""")

/**
 * Finds the headings (plan T3.3.1): the PDF's bookmarks if it has them, else its contents page, else the look of the
 * lines. The last is a guess from size, weight and numbering.
 */
internal object Headings {
    fun find(
        pages: List<DocumentPage>,
        layout: PdfLayout,
        blocks: Map<Int, List<PageBlock>> = emptyMap(),
    ): List<Heading> {
        val lines = pages.associate { it.number to nonEmpty(it.text) }
        val outline = fromOutline(layout.outline, lines)
        if (outline.isNotEmpty()) return outline
        val contents = pages.firstNotNullOfOrNull { fromContents(it, lines) }.orEmpty()
        return contents.ifEmpty { inferred(pages, layout, blocks) }
    }

    fun nonEmpty(text: String): List<String> = text.lines().map(String::trim).filter(String::isNotEmpty)

    /** The same words, whatever the spacing, case or Markdown marks. */
    fun key(line: String): String = line.trimStart('#').filterNot(Char::isWhitespace).lowercase()

    /** Turns headings in reading order into a tree with page ranges. */
    fun sections(
        headings: List<Heading>,
        pageCount: Int,
    ): List<DocumentSection> {
        val open = mutableListOf<Int>()
        val tree = mutableListOf<DocumentSection>()
        headings.forEachIndexed { id, heading ->
            while (open.isNotEmpty() && headings[open.last()].level >= heading.level) open.removeAt(open.lastIndex)
            val parent = open.lastOrNull()
            tree += DocumentSection(id, parent, open.size + 1, heading.title, heading.page, pageCount, heading.source)
            open += id
        }
        return tree.map { section ->
            val next = headings.drop(section.id + 1).firstOrNull { it.level <= headings[section.id].level }
            // A heading at the top of its page leaves nothing of that page to the section before.
            val end = next?.let { if (it.line == 0) it.page - 1 else it.page } ?: pageCount
            section.copy(endPage = maxOf(section.startPage, end))
        }
    }

    private fun fromOutline(
        outline: List<OutlineEntry>,
        lines: Map<Int, List<String>>,
    ): List<Heading> {
        var page = 1
        return outline.mapNotNull { entry ->
            // Entries that go backwards, such as a list of figures, would break the page ranges.
            if (entry.page < page || entry.page !in lines) return@mapNotNull null
            page = entry.page
            val at = lines.getValue(entry.page).indexOfFirst { key(it) == key(entry.title) }
            Heading(entry.level, entry.title, entry.page, maxOf(0, at), HeadingSource.OUTLINE)
        }
    }

    /** The titles listed on a contents page, each looked up on the pages after it, so printed numbers are not needed. */
    private fun fromContents(
        page: DocumentPage,
        lines: Map<Int, List<String>>,
    ): List<Heading>? {
        val own = lines.getValue(page.number)
        if (own.none { CONTENTS_TITLE.matches(it) }) return null
        val titles =
            own.mapNotNull {
                CONTENTS_LINE
                    .matchEntire(it)
                    ?.groupValues
                    ?.get(1)
                    ?.trim()
            }
        if (titles.size < MIN_CONTENTS_LINES) return null
        var from = page.number + 1
        val found =
            titles.mapNotNull { title ->
                val wanted = key(title)
                val at =
                    lines.keys
                        .filter { it >= from }
                        .sorted()
                        .firstOrNull { n -> lines.getValue(n).any { key(it) == wanted } }
                at?.let {
                    from = it
                    Heading(
                        numberedLevel(title) ?: 1,
                        title,
                        it,
                        lines.getValue(it).indexOfFirst { l ->
                            key(l) == wanted
                        },
                        HeadingSource.CONTENTS,
                    )
                }
            }
        return found.takeIf { it.size >= MIN_CONTENTS_LINES }
    }

    private fun inferred(
        pages: List<DocumentPage>,
        layout: PdfLayout,
        blocks: Map<Int, List<PageBlock>>,
    ): List<Heading> {
        val body = bodySize(layout)
        val boldIsRare =
            layout.lines.values
                .flatten()
                .let { all -> all.count { it.bold } * 2 < all.size }
        val large =
            layout.lines.values
                .flatten()
                .filter { it.size >= body * BIGGER }
                .map { it.size.roundToInt() }
        val sizes = large.distinct().sortedDescending()
        val cleaned = TextCleanup.withoutRunningLines(pages)
        return cleaned.flatMapIndexed { n, page ->
            val styled = layout.lines[page.number].orEmpty().associateBy { key(it.text) }
            val lines = nonEmpty(page.text)
            val all = nonEmpty(pages[n].text)
            // A short row of a table or a caption can look just like a title.
            val inBlocks =
                blocks[page.number]
                    .orEmpty()
                    .flatMap { it.text.lines() }
                    .map(::key)
                    .toSet()
            val code = fenced(lines)
            lines.mapIndexedNotNull { i, line ->
                if (i in code || key(line) in inBlocks || CAPTION.matches(line)) return@mapIndexedNotNull null
                val style = styled[key(line)]
                val level =
                    MARKDOWN
                        .matchEntire(line)
                        ?.groupValues
                        ?.get(1)
                        ?.length
                        ?: if (style == null) {
                            plainLevel(line, lines.getOrNull(i - 1).orEmpty(), styled.isEmpty())
                        } else {
                            styledLevel(style, body, boldIsRare, sizes)
                        }
                level?.let {
                    val title = line.trimStart('#', ' ')
                    Heading(it.coerceAtMost(MAX_LEVEL), title, page.number, all.indexOf(line), HeadingSource.INFERRED)
                }
            }
        }
    }

    /** The size most letters are printed in. */
    private fun bodySize(layout: PdfLayout): Float =
        layout.lines.values
            .flatten()
            .groupBy { it.size.roundToInt() }
            .maxByOrNull { (_, lines) -> lines.sumOf { it.text.length } }
            ?.value
            ?.first()
            ?.size ?: 0f

    private fun styledLevel(
        line: StyledLine,
        body: Float,
        boldIsRare: Boolean,
        sizes: List<Int>,
    ): Int? {
        val numbered = numberedLevel(line.text)
        val large = line.size >= body * BIGGER
        val heavy = line.bold && boldIsRare
        return when {
            !couldBeTitle(line.text) || !(large || heavy) -> null
            numbered != null -> numbered
            large -> sizes.indexOf(line.size.roundToInt()) + 1
            else -> sizes.size + 1
        }
    }

    /** Without styles only numbering tells; text that never had any also shows headings by standing alone. */
    private fun plainLevel(
        line: String,
        previous: String,
        unstyled: Boolean,
    ): Int? =
        when {
            !couldBeTitle(line) || !unstyled -> null
            else -> numberedLevel(line) ?: 1.takeIf { looksLikeTitle(line, previous) }
        }

    /** A heading in text that carries no styles, judged from the line and the one before. */
    private fun looksLikeTitle(
        line: String,
        previous: String,
    ): Boolean {
        val words = line.split(' ')
        val letters = line.filter(Char::isLetter)
        val capitals = letters.length >= MIN_CAPITALS && letters.all(Char::isUpperCase)
        // A short title on its own, not the tail of a sentence that wrapped.
        val alone =
            (previous.isEmpty() || SENTENCE_END.containsMatchIn(previous)) &&
                line.first().isUpperCase() &&
                line.none { it in "=,;" } &&
                words.size <= MAX_TITLE_WORDS &&
                words.last().lowercase() !in DANGLING
        return line.length <= MAX_TITLE && !SENTENCE_END.containsMatchIn(line) && (capitals || alone)
    }

    /** Which of [lines] are code between ``` marks, the marks included. */
    fun fenced(lines: List<String>): Set<Int> {
        val inside = mutableSetOf<Int>()
        var open = false
        lines.forEachIndexed { i, line ->
            val mark = line.startsWith(FENCE)
            if (open || mark) inside += i
            if (mark) open = !open
        }
        return inside
    }

    private fun numberedLevel(line: String): Int? {
        val numbers = NUMBERED.matchEntire(line)?.groupValues?.get(1)
        return when {
            numbers != null -> numbers.count { it == '.' } + 1
            CHAPTER.matches(line) -> 1
            SECTION_WORD.matches(line) -> 2
            else -> null
        }
    }

    private fun couldBeTitle(line: String) =
        line.length <= MAX_HEADING &&
            line.split(' ').size <= MAX_WORDS &&
            line.any(Char::isLetter) &&
            line.last() !in ".,;:!?"
}
