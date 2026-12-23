package com.gru.app.core.ingestion

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentElement
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.DocumentStructure
import com.gru.app.core.model.ElementType
import java.security.MessageDigest

/** [maxTokens] is the size a chunk is packed up to; [overlapSentences] repeats that many when a paragraph is cut. */
data class ChunkingConfig(
    val maxTokens: Int,
    val overlapSentences: Int,
)

/** Chosen on the seed retrieval set (D-039). Change it together with [CHUNKER_VERSION] and `chunkingConfig`. */
val CHUNKING = ChunkingConfig(maxTokens = 64, overlapSentences = 0)

/** Documents chunked by another version are cut again when the library is next opened. */
const val CHUNKER_VERSION = "3"

/** A definition or formula may run this far over, to stay with what explains it; the search model reads 512. */
private const val KEPT_TOGETHER = 2
private const val ID_CHARS = 32
private const val PATH_SEPARATOR = " > "

private val SENTENCES = Regex("""(?<=[.!?])\s+""")
private val SPACES = Regex("""\s+""")

// Which type a chunk of several blocks is called by, most telling first.
private val PRECEDENCE =
    listOf(
        ElementType.TABLE,
        ElementType.FORMULA,
        ElementType.CODE,
        ElementType.DEFINITION,
        ElementType.CALLOUT,
        ElementType.FIGURE_CAPTION,
        ElementType.LIST,
        ElementType.PARAGRAPH,
    )

private val INTRODUCED = setOf(ElementType.LIST, ElementType.TABLE, ElementType.FORMULA, ElementType.CODE)

/**
 * Source-aware chunking (plan Part 3.4): a chunk never crosses a page or a section, is made of whole blocks where
 * they fit, and keeps a definition or formula with its neighbours. Headings are not repeated in the text; they are
 * the chunk's section.
 */
class Chunker(
    private val config: ChunkingConfig = CHUNKING,
    /** How many tokens the search model sees in a text. */
    private val count: (String) -> Int = { it.split(SPACES).count(String::isNotEmpty) },
) {
    private val cutter = Cutter(config, count)

    fun chunk(
        pages: List<DocumentPage>,
        structure: DocumentStructure,
        version: Int = 1,
        parserVersion: String = "",
    ): List<DocumentChunk> {
        val documentId = pages.firstOrNull()?.documentId ?: return emptyList()
        val confidence = pages.associate { it.number to it.confidence }
        val pieces = pack(keepTogether(blocks(structure)).flatMap(cutter::fit))
        val seen = mutableMapOf<String, Int>()
        val chunks =
            pieces.mapIndexed { position, piece ->
                val path = path(piece.section, structure.sections)
                val identity = listOf(documentId, piece.page, path, piece.text).joinToString("\n")
                val occurrence = seen.merge(identity, 1, Int::plus)
                DocumentChunk(
                    documentId = documentId,
                    page = piece.page,
                    position = position,
                    heading = piece.section?.let { structure.sections[it].title },
                    text = piece.text,
                    id = hash("$identity\n$occurrence"),
                    version = version,
                    sectionId = piece.section,
                    sectionPath = path,
                    type = PRECEDENCE.first { it in piece.types },
                    confidence = confidence[piece.page],
                    contentHash = hash(piece.text),
                    parserVersion = parserVersion,
                    chunkerVersion = CHUNKER_VERSION,
                )
            }
        return chunks.mapIndexed { i, chunk ->
            chunk.copy(previousId = chunks.getOrNull(i - 1)?.id, nextId = chunks.getOrNull(i + 1)?.id)
        }
    }

    /** The structure's blocks in reading order, with a heading that has nothing under it kept as text. */
    private fun blocks(structure: DocumentStructure): List<Piece> {
        val sections = structure.sections
        val used = structure.elements.mapNotNull { it.section }.toSet()
        val bare = sections.filter { s -> s.id !in used && sections.none { it.parent == s.id } }.toMutableList()
        val out = mutableListOf<Piece>()

        fun addBare(before: (DocumentSection) -> Boolean) {
            while (bare.isNotEmpty() && before(bare.first())) {
                val section = bare.removeAt(0)
                out += Piece(section.startPage, section.id, listOf(ElementType.PARAGRAPH), section.title)
            }
        }
        for (element in structure.elements) {
            addBare { it.id < (element.section ?: -1) }
            out += piece(element)
        }
        addBare { true }
        return out
    }

    private fun piece(element: DocumentElement) = Piece(element.page, element.section, listOf(element.type), element.text)

    private fun keepTogether(blocks: List<Piece>): List<List<Piece>> {
        val groups = mutableListOf<MutableList<Piece>>()
        for (block in blocks) {
            val group = groups.lastOrNull()
            val previous = group?.last()
            val joins = previous != null && samePlace(previous, block) && belongTogether(previous, block)
            if (joins && count(group.joinToString("\n") { it.text } + "\n" + block.text) <= config.maxTokens * KEPT_TOGETHER) {
                group += block
            } else {
                groups += mutableListOf(block)
            }
        }
        return groups
    }

    private fun belongTogether(
        first: Piece,
        second: Piece,
    ): Boolean {
        val a = first.types.single()
        val b = second.types.single()
        return when {
            a == ElementType.FORMULA || b == ElementType.FORMULA -> true
            a == ElementType.DEFINITION -> b == ElementType.PARAGRAPH
            a == ElementType.FIGURE_CAPTION -> b == ElementType.TABLE
            a == ElementType.TABLE -> b == ElementType.FIGURE_CAPTION
            else -> first.text.endsWith(':') && b in INTRODUCED
        }
    }

    /** Joins neighbours on the same page and in the same section up to the limit; a table stays on its own. */
    private fun pack(pieces: List<Piece>): List<Piece> {
        val out = mutableListOf<Piece>()
        for (piece in pieces) {
            val last = out.lastOrNull()
            val joined = last?.let { it.text + "\n" + piece.text }
            val open = last != null && samePlace(last, piece) && ElementType.TABLE !in last.types + piece.types
            if (open && count(joined!!) <= config.maxTokens) {
                out[out.lastIndex] = last.copy(types = last.types + piece.types, text = joined)
            } else {
                out += piece
            }
        }
        return out
    }
}

private fun samePlace(
    a: Piece,
    b: Piece,
) = a.page == b.page && a.section == b.section

private fun path(
    section: Int?,
    sections: List<DocumentSection>,
): String =
    generateSequence(section?.let(sections::get)) { it.parent?.let(sections::get) }
        .map { it.title }
        .toList()
        .asReversed()
        .joinToString(PATH_SEPARATOR)

private fun hash(text: String): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest(text.toByteArray())
        .joinToString("") { "%02x".format(it) }
        .take(ID_CHARS)

/** A block, or several that belong together. */
private data class Piece(
    val page: Int,
    val section: Int?,
    val types: List<ElementType>,
    val text: String,
)

/** Cuts what is longer than a chunk. */
private class Cutter(
    private val config: ChunkingConfig,
    private val count: (String) -> Int,
) {
    /** A group kept whole if it fits, else its blocks, with any that are too long cut. */
    fun fit(group: List<Piece>): List<Piece> {
        if (group.size > 1) {
            return listOf(group.first().copy(types = group.flatMap { it.types }, text = group.joinToString("\n") { it.text }))
        }
        val block = group.single()
        if (count(block.text) <= config.maxTokens) return group
        val parts =
            when (block.types.single()) {
                ElementType.TABLE -> rows(block.text)
                ElementType.LIST, ElementType.CODE -> gather(block.text.lines(), "\n", 0)
                else -> gather(block.text.split(SENTENCES).flatMap(::words), " ", config.overlapSentences)
            }
        return parts.map { block.copy(text = it) }
    }

    /** Every part of a cut table starts with its first row, so that the columns keep their names. */
    private fun rows(table: String): List<String> {
        val lines = table.lines()
        val header = lines.first()
        val room = config.maxTokens - count(header)
        if (lines.size < 2 || room <= 0) return gather(lines, "\n", 0)
        return gather(lines.drop(1), "\n", 0, room).map { "$header\n$it" }
    }

    /** A sentence longer than a chunk is cut between words. */
    private fun words(sentence: String): List<String> =
        if (count(sentence) <= config.maxTokens) listOf(sentence) else gather(sentence.split(' '), " ", 0)

    private fun gather(
        items: List<String>,
        separator: String,
        overlap: Int,
        limit: Int = config.maxTokens,
    ): List<String> {
        val parts = mutableListOf<String>()
        val current = mutableListOf<String>()
        var size = 0
        var fresh = 0
        for (item in items) {
            val tokens = count(item)
            if (fresh > 0 && size + tokens > limit) {
                parts += current.joinToString(separator)
                val carried = current.takeLast(overlap).filter { count(it) + tokens <= limit }
                current.clear()
                current += carried
                size = carried.sumOf(count)
                fresh = 0
            }
            current += item
            size += tokens
            fresh++
        }
        if (fresh > 0) parts += current.joinToString(separator)
        return parts
    }
}
