package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.ingestion.DocumentFiles
import com.gru.app.core.ingestion.PdfBoxOutliner
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.DocumentType
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val TAG = "STRUCTURE"
private const val TOP = 740f
private const val BOTTOM = 80f
private const val LEFT = 72f
private const val LINE_CHARS = 80

private val SUBHEADINGS = listOf("Key ideas", "How it works", "A closer look", "Worked example", "Common mistakes", "Where it is used")

/**
 * Heading detection on PDFs laid out from the seed documents (plan Part 3.3). The layouts are made here, with
 * running headers, captions, lists and tables as traps; real textbooks are not covered.
 */
class StructureSeedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** How headings are printed. */
    private enum class Style { SIZES, BOLD_NUMBERED, BOOKMARKS, CONTENTS }

    private data class Block(
        val title: String,
        val level: Int,
        val paragraphs: List<String>,
    )

    /** Writes lines down pages, remembering where each heading landed. */
    private class Writer(
        private val pdf: PDDocument,
        private val header: String,
    ) {
        var page: PDPage? = null
        private var stream: PDPageContentStream? = null
        private var y = 0f

        fun newPage() {
            stream?.let { line(it, "Page ${pdf.numberOfPages}", PDType1Font.HELVETICA, 9f, 40f) }
            stream?.close()
            val next = PDPage()
            pdf.addPage(next)
            page = next
            stream = PDPageContentStream(pdf, next)
            line(stream!!, header, PDType1Font.HELVETICA, 9f, 770f)
            y = TOP
        }

        fun write(
            text: String,
            font: PDFont = PDType1Font.TIMES_ROMAN,
            size: Float = 11f,
            space: Float = 0f,
        ) {
            if (page == null || y - space - size < BOTTOM) newPage()
            y -= space
            line(stream!!, text, font, size, y)
            y -= size * 1.5f
        }

        fun paragraph(text: String) {
            var line = ""
            for (word in text.split(' ')) {
                if (line.length + word.length + 1 > LINE_CHARS) {
                    write(line)
                    line = word
                } else {
                    line = if (line.isEmpty()) word else "$line $word"
                }
            }
            write(line)
            y -= 8f
        }

        fun finish() {
            stream?.let { line(it, "Page ${pdf.numberOfPages}", PDType1Font.HELVETICA, 9f, 40f) }
            stream?.close()
        }

        private fun line(
            into: PDPageContentStream,
            text: String,
            font: PDFont,
            size: Float,
            at: Float,
        ) {
            into.beginText()
            into.setFont(font, size)
            into.newLineAtOffset(LEFT, at)
            into.showText(text.filter { it.code in 32..255 })
            into.endText()
        }
    }

    private fun documents(): List<Pair<String, List<Block>>> {
        val rows =
            InstrumentationRegistry
                .getInstrumentation()
                .context.assets
                .open("seed-docs/v1/passages.jsonl")
                .bufferedReader()
                .readLines()
                .filter { it.isNotBlank() }
                .map(::JSONObject)
        return rows.groupBy { it.getString("title") }.map { (title, passages) ->
            title to
                passages.map { it.getString("text") }.chunked(2).mapIndexed { i, two -> Block(SUBHEADINGS[i % SUBHEADINGS.size], 2, two) }
        }
    }

    private fun label(
        style: Style,
        chapter: Int,
        section: Int,
        title: String,
    ) = when {
        style != Style.BOLD_NUMBERED -> title
        section == 0 -> "Chapter $chapter $title"
        else -> "$chapter.$section $title"
    }

    /** Returns the headings put into the PDF as (level, title, page). */
    private fun write(
        file: File,
        style: Style,
        chapters: List<Pair<String, List<Block>>>,
    ): List<Triple<Int, String, Int>> {
        val expected = mutableListOf<Triple<Int, String, Int>>()
        PDDocument().use { pdf ->
            val outline = PDDocumentOutline()
            val writer = Writer(pdf, "Science for school, revision book")
            if (style == Style.CONTENTS) {
                writer.newPage()
                writer.write("Contents", PDType1Font.TIMES_ROMAN, 11f)
                chapters.forEachIndexed { c, chapter -> writer.write("${chapter.first} ........ ${c + 2}") }
            }
            chapters.forEachIndexed { c, (title, blocks) ->
                writer.newPage()
                var chapterItem: PDOutlineItem? = null

                fun heading(
                    text: String,
                    level: Int,
                ) {
                    val bold = style == Style.BOLD_NUMBERED
                    val size =
                        if (bold) {
                            11f
                        } else if (level == 1) {
                            18f
                        } else {
                            14f
                        }
                    val font = if (style == Style.CONTENTS) PDType1Font.TIMES_ROMAN else PDType1Font.HELVETICA_BOLD
                    // With a contents page only the chapters are listed, printed like the body.
                    writer.write(text, font, if (style == Style.CONTENTS) 11f else size, 14f)
                    expected += Triple(level, text, pdf.numberOfPages)
                    if (style == Style.BOOKMARKS) {
                        val item =
                            PDOutlineItem().apply {
                                this.title = text
                                destination = PDPageFitDestination().also { it.page = writer.page }
                            }
                        if (level == 1) {
                            outline.addLast(item)
                            chapterItem = item
                        } else {
                            chapterItem!!.addLast(item)
                        }
                    }
                }
                heading(label(style, c + 1, 0, title), 1)
                blocks.forEachIndexed { s, block ->
                    if (style != Style.CONTENTS) heading(label(style, c + 1, s + 1, block.title), 2)
                    block.paragraphs.forEach(writer::paragraph)
                    when (s % 3) {
                        0 -> writer.write("Figure ${c + 1}: A diagram of the idea")
                        1 -> listOf("- read the question twice", "- write the units").forEach { writer.write(it) }
                        else -> writer.paragraph("Note: a short reminder for the student.")
                    }
                }
            }
            writer.finish()
            if (style == Style.BOOKMARKS) pdf.documentCatalog.documentOutline = outline
            pdf.save(file)
        }
        return expected
    }

    private fun valid(sections: List<DocumentSection>) =
        sections.all { s ->
            val parent = s.parent?.let { sections[it] }
            s.startPage <= s.endPage &&
                (parent == null || (parent.id < s.id && s.startPage >= parent.startPage && s.endPage <= parent.endPage))
        }

    @Test
    fun headingsOfTheSeedDocuments() =
        runBlocking {
            PDFBoxResourceLoader.init(context)
            val files = FileStore(File(context.cacheDir, "structure-seed")).also { it.ensureLayout() }
            val store = DocumentStore.open(context)
            val structures = Structures(store, files, PdfBoxOutliner(context))
            val chapters = documents()
            val results = mutableMapOf<Style, Pair<Double, Double>>()
            for (style in Style.entries) {
                val id = "seed-${style.name.lowercase()}-${System.nanoTime()}"
                val file = files.resolve(StorageArea.DOCUMENTS, DocumentFiles.original(id, 1, DocumentType.PDF))
                file.parentFile?.mkdirs()
                val expected = write(file, style, chapters)
                val document = Document(id, style.name, id, file.length(), 1)
                store.insert(document)
                PdfBoxTextExtractor(context).extract(file, 1) { number, _, page -> store.addPage(DocumentPage(id, number, page.text)) }
                val begin = System.nanoTime()
                val built = structures.of(document)
                val took = (System.nanoTime() - begin) / 1_000_000
                val found = built.sections.map { Triple(it.level, it.title, it.startPage) }
                val right = expected.count { it in found }
                val precision = if (found.isEmpty()) 0.0 else right.toDouble() / found.size
                val recall = right.toDouble() / expected.size
                results[style] = precision to recall
                println(
                    "$TAG style=$style expected=${expected.size} found=${found.size} precision=$precision recall=$recall " +
                        "valid=${valid(built.sections)} source=${built.sections.firstOrNull()?.source} elements=" +
                        "${built.elements.groupingBy { it.type }.eachCount()} ms=$took",
                )
                (found - expected.toSet()).take(5).forEach { println("$TAG extra $it") }
                (expected - found.toSet()).take(5).forEach { println("$TAG missed $it") }
                assertTrue("tree is not valid", valid(built.sections))
                store.delete(id)
            }
            results.forEach { (style, score) -> assertTrue("$style $score", score.first >= 0.9 && score.second >= 0.9) }
        }
}
