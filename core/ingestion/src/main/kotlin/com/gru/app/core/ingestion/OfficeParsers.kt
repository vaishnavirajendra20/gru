package com.gru.app.core.ingestion

import com.gru.app.core.model.AppError
import com.gru.app.core.model.DocumentType
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory

/** A small zipped file can unpack to gigabytes, so each part is read only up to this. */
private const val MAX_PART_BYTES = 20 * 1024 * 1024

private fun ZipFile.part(name: String): ByteArray? {
    val entry = getEntry(name) ?: return null
    val out = ByteArrayOutputStream()
    getInputStream(entry).use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (out.size() + read > MAX_PART_BYTES) throw Unreadable(AppError.FileTooLarge)
            out.write(buffer, 0, read)
        }
    }
    return out.toByteArray()
}

private fun parseXml(
    xml: ByteArray,
    handler: DefaultHandler,
) {
    // Office files have no document type; one would only be there to expand entities.
    if (String(xml, Charsets.ISO_8859_1).contains("<!DOCTYPE")) throw Unreadable(AppError.ParseFailed)
    SAXParserFactory.newInstance().newSAXParser().parse(InputSource(xml.inputStream()), handler)
}

/** Collects the text runs of WordprocessingML or DrawingML: [prefix] is `w` or `a`. */
private class Text(
    private val prefix: String,
) : DefaultHandler() {
    val pages = mutableListOf(StringBuilder())
    private val paragraph = StringBuilder()
    private var inText = false
    private var heading = false

    override fun startElement(
        uri: String?,
        localName: String?,
        qName: String,
        attributes: Attributes,
    ) {
        when (qName) {
            "$prefix:t" -> inText = true
            "$prefix:tab" -> paragraph.append(' ')
            "$prefix:pStyle" -> heading = attributes.getValue("$prefix:val")?.startsWith("Heading") == true
            "$prefix:br" -> if (attributes.getValue("$prefix:type") == "page") newPage() else paragraph.append('\n')
        }
    }

    override fun characters(
        ch: CharArray,
        start: Int,
        length: Int,
    ) {
        if (inText) paragraph.append(ch, start, length)
    }

    override fun endElement(
        uri: String?,
        localName: String?,
        qName: String,
    ) {
        if (qName == "$prefix:t") inText = false
        if (qName == "$prefix:p") endParagraph()
    }

    private fun endParagraph() {
        // The chunker reads "# " as a heading.
        if (heading && paragraph.isNotBlank()) pages.last().append("# ")
        pages.last().append(paragraph).append('\n')
        paragraph.clear()
        heading = false
    }

    private fun newPage() {
        if (paragraph.isNotEmpty()) endParagraph()
        pages += StringBuilder()
    }
}

/** A Word document: page breaks the author made are kept, and long stretches are cut like plain text. */
class DocxParser : DocumentParser {
    override val types = setOf(DocumentType.DOCX)

    override suspend fun parse(
        files: List<File>,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError? {
        val text = Text("w")
        ZipFile(files.first()).use { zip ->
            parseXml(zip.part("word/document.xml") ?: return AppError.ParseFailed, text)
        }
        return emit(text.pages.flatMap { Paginator.pages(it.toString()) }, fromPage, onPage)
    }
}

/** A presentation: one page per slide, in the order the presentation shows them. */
class SlidesParser : DocumentParser {
    override val types = setOf(DocumentType.SLIDES)

    override suspend fun parse(
        files: List<File>,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError? {
        val slides =
            ZipFile(files.first()).use { zip ->
                order(zip).map { name ->
                    val text = Text("a")
                    parseXml(zip.part(name) ?: return AppError.ParseFailed, text)
                    text.pages.joinToString("\n").trim()
                }
            }
        return emit(slides, fromPage, onPage)
    }

    /** The slide files, in the order of the slide list; the file numbers need not follow it. */
    private fun order(zip: ZipFile): List<String> {
        val targets = mutableMapOf<String, String>()
        val ids = mutableListOf<String>()
        val handler =
            object : DefaultHandler() {
                override fun startElement(
                    uri: String?,
                    localName: String?,
                    qName: String,
                    attributes: Attributes,
                ) {
                    if (qName == "Relationship") targets[attributes.getValue("Id")] = attributes.getValue("Target")
                    if (qName == "p:sldId") attributes.getValue("r:id")?.let(ids::add)
                }
            }
        for (name in listOf("ppt/_rels/presentation.xml.rels", "ppt/presentation.xml")) {
            parseXml(zip.part(name) ?: throw Unreadable(AppError.ParseFailed), handler)
        }
        return ids.mapNotNull { id -> targets[id]?.let { "ppt/" + it.removePrefix("/ppt/") } }
    }
}
