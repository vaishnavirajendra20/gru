package com.gru.app.core.ingestion

import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.OcrProvider
import com.gru.app.core.aiapi.TextBlock
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.PageSource
import java.io.File

/** What a parser got from one page without recognising anything. */
data class ParsedPage(
    val text: String,
    val lines: List<TextLine> = emptyList(),
    /** The share of the page covered by pictures, 0 to 1. */
    val pictures: Float = 0f,
)

/** Pictures of pages for recognition. */
interface PageImages {
    /** Page [number] of a PDF or image document, straightened; null when it cannot be drawn. */
    fun page(
        documentId: String,
        type: DocumentType,
        originals: List<File>,
        number: Int,
    ): ImageRef?

    fun discard(image: ImageRef)
}

data class ReadPage(
    val page: DocumentPage,
    val blocks: List<PageBlock>,
)

/** The lines read from one picture of a page, placed in shares of the page. */
private class Recognised(
    val lines: List<TextBlock>,
    val image: ImageRef,
    private val latex: Map<String, String>,
) {
    fun withLatex(block: PageBlock) = if (block.type == BlockType.FORMULA) block.copy(latex = latex[block.text]) else block
}

private const val ENOUGH_LETTERS = 25
private const val PICTURE_PAGE = 0.2f
private const val GARBLED = 0.2

/**
 * Decides page by page whether the text in the file will do or the page has to be recognised (plan T3.2.1), and
 * records where the text came from and how sure it is (T3.2.4).
 */
class PageReader(
    private val images: PageImages,
    private val ocr: OcrProvider,
    formulas: MathRecognitionProvider? = null,
) {
    private val formulas = formulas?.let(::FormulaPass)

    suspend fun read(
        documentId: String,
        type: DocumentType,
        originals: List<File>,
        number: Int,
        parsed: ParsedPage,
    ): ReadPage {
        val scannable = type == DocumentType.PDF || type == DocumentType.IMAGE
        val text = if (scannable) TextCleanup.repair(parsed.text) else parsed.text
        val embedded = DocumentPage(documentId, number, text)
        val asIs = ReadPage(embedded, if (scannable) PageLayout.analyse(parsed.lines).blocks else emptyList())
        if (!scannable || !needsRecognition(type, text, parsed.pictures)) return asIs

        // A PDF page with neither pictures nor text is most likely blank, and is not a failure.
        val blank = type == DocumentType.PDF && text.isBlank() && parsed.pictures == 0f
        val unread = ReadPage(embedded.copy(source = if (blank) PageSource.EMBEDDED else PageSource.NONE), asIs.blocks)
        val found = recognise(documentId, type, originals, number) ?: return unread
        val layout = PageLayout.analyse(found.lines.map(::line))
        val recognised = TextCleanup.repair(layout.text)
        return when {
            recognised.isBlank() -> {
                if (text.isBlank()) unread else asIs
            }

            letters(recognised) <= letters(text) -> {
                asIs
            }

            else -> {
                val page = DocumentPage(documentId, number, recognised, PageSource.OCR, confidence(found.lines))
                val blocks = layout.blocks.map { found.withLatex(it) }
                ReadPage(page, blocks + selectable(found.lines, found.image))
            }
        }
    }

    suspend fun release() {
        ocr.release()
        formulas?.release()
    }

    private fun needsRecognition(
        type: DocumentType,
        text: String,
        pictures: Float,
    ): Boolean {
        val letters = letters(text)
        val garbled = text.count { it == '\uFFFD' } > text.length * GARBLED
        return type == DocumentType.IMAGE || garbled || letters == 0 || (letters < ENOUGH_LETTERS && pictures >= PICTURE_PAGE)
    }

    private suspend fun recognise(
        documentId: String,
        type: DocumentType,
        originals: List<File>,
        number: Int,
    ): Recognised? {
        val image = images.page(documentId, type, originals, number) ?: return null
        return try {
            (ocr.recognize(image, setOf("en")) as? AppResult.Ok)?.value?.let { blocks ->
                val (lines, latex) = formulas?.read(image, blocks) ?: (blocks to emptyMap())
                Recognised(scale(lines, image), image, latex)
            }
        } finally {
            images.discard(image)
        }
    }

    private fun scale(
        blocks: List<TextBlock>,
        image: ImageRef,
    ) = blocks.map { block ->
        block.copy(
            box =
                block.box?.let {
                    it.copy(
                        it.left / image.width,
                        it.top / image.height,
                        it.right / image.width,
                        it.bottom / image.height,
                    )
                },
        )
    }

    private fun line(block: TextBlock): TextLine {
        val box = block.box
        return TextLine(block.text.raw, box?.left ?: 0f, box?.top ?: 0f, box?.right ?: 1f, box?.bottom ?: 1f, block.confidence)
    }

    /** The recognised lines, placed on the page as printed. */
    private fun selectable(
        blocks: List<TextBlock>,
        image: ImageRef,
    ): List<PageBlock> =
        PageLayout.readingOrder(blocks.map(::line)).map {
            val box = Straighten.undo(PageBox(it.left, it.top, it.right, it.bottom), image.width, image.height, image.turned)
            PageBlock(BlockType.LINE, TextCleanup.repair(it.text), box.left, box.top, box.right, box.bottom)
        }

    /** Longer lines count for more. */
    private fun confidence(blocks: List<TextBlock>): Float {
        val total = blocks.sumOf { it.text.raw.length }
        return if (total == 0) 0f else (blocks.sumOf { (it.confidence * it.text.raw.length).toDouble() } / total).toFloat()
    }

    private fun letters(text: String) = text.count(Char::isLetterOrDigit)
}
