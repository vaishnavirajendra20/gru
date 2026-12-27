package com.gru.app.core.ingestion

import com.gru.app.core.model.AppError
import com.gru.app.core.model.DocumentType
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/** Raised to [ImportPipeline] by a parser for a file it cannot read. */
internal class Unreadable(
    val error: AppError,
) : IOException()

internal const val MAX_PAGES = 2000
private const val PAGE_CHARS = 2600
private const val PAGE_LINES = 45

/** Reads the text of one kind of document page by page. */
interface DocumentParser {
    val types: Set<DocumentType>

    /**
     * Calls [onPage] for pages [fromPage] to the total, in order. [files] are the originals. Returns null when all of
     * them were read.
     */
    suspend fun parse(
        files: List<File>,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError?
}

class PdfParser(
    private val extractor: PdfTextExtractor,
) : DocumentParser {
    override val types = setOf(DocumentType.PDF)

    override suspend fun parse(
        files: List<File>,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError? = extractor.extract(files.first(), fromPage, onPage)
}

/** A picture has no text of its own; each one is a page, to be recognised. */
class ImageParser : DocumentParser {
    override val types = setOf(DocumentType.IMAGE)

    override suspend fun parse(
        files: List<File>,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError? {
        for (number in fromPage..files.size) onPage(number, files.size, ParsedPage("", pictures = 1f))
        return null
    }
}

/** UTF-8, or UTF-16 when it says so; anything else is taken for the Windows code page that older editors write. */
internal fun decodeText(bytes: ByteArray): String {
    val unicode =
        when {
            bytes.size > 1 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE
            bytes.size > 1 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE
            else -> null
        }
    if (unicode != null) return String(bytes, unicode).removePrefix("\uFEFF")
    val text =
        try {
            Charsets.UTF_8
                .newDecoder()
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (ignored: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
    return text.removePrefix("\uFEFF")
}

/** Plain text and Markdown. Neither has pages, so the text is cut into pages of a screenful. */
class TextParser : DocumentParser {
    override val types = setOf(DocumentType.TEXT, DocumentType.MARKDOWN)

    override suspend fun parse(
        files: List<File>,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError? {
        val text = decodeText(files.first().readBytes())
        if (text.any { it == '\u0000' }) return AppError.ParseFailed
        return emit(Paginator.pages(text), fromPage, onPage)
    }
}

internal suspend fun emit(
    pages: List<String>,
    fromPage: Int,
    onPage: suspend (Int, Int, ParsedPage) -> Unit,
): AppError? {
    if (pages.none(String::isNotBlank)) return AppError.ParseFailed
    if (pages.size > MAX_PAGES) return AppError.FileTooLarge
    for (number in fromPage..pages.size) onPage(number, pages.size, ParsedPage(pages[number - 1]))
    return null
}

/** Cuts running text into pages, preferably at an empty line. The same text always gives the same pages. */
internal object Paginator {
    fun pages(text: String): List<String> {
        val pages = mutableListOf<String>()
        val page = mutableListOf<String>()
        var length = 0

        fun cut(at: Int) {
            pages += page.subList(0, at).joinToString("\n").trim()
            repeat(at) { page.removeAt(0) }
            length = page.sumOf { it.length }
        }

        for (line in text.lineSequence().flatMap { it.chunked(PAGE_CHARS).ifEmpty { listOf("") } }) {
            if (page.isNotEmpty() && (length + line.length > PAGE_CHARS || page.size >= PAGE_LINES)) {
                val blank = page.indexOfLast(String::isBlank)
                cut(if (blank > page.size / 2) blank else page.size)
            }
            page += line
            length += line.length
        }
        if (page.isNotEmpty()) cut(page.size)
        return pages.filter(String::isNotEmpty)
    }
}
