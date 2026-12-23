package com.gru.app.core.ingestion

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File

private const val MAIN_MEMORY_BYTES = 32L * 1024 * 1024

/** A damaged outline can point back to itself. */
private const val MAX_ENTRIES = 1000
private const val MAX_DEPTH = 6
private const val BOLD_WEIGHT = 600f

/** Reads bookmarks and the size and weight of every line with PdfBox. */
class PdfBoxOutliner(
    context: Context,
) : PdfOutliner {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    override fun layout(file: File): PdfLayout =
        runCatching {
            PDDocument.load(file, MemoryUsageSetting.setupMixed(MAIN_MEMORY_BYTES)).use { document ->
                val outline = mutableListOf<OutlineEntry>()
                runCatching { document.documentCatalog.documentOutline?.let { walk(document, it, 1, outline) } }
                PdfLayout(outline, lines(document))
            }
        }.getOrDefault(PdfLayout())

    private fun walk(
        document: PDDocument,
        node: PDOutlineNode,
        level: Int,
        into: MutableList<OutlineEntry>,
    ) {
        var item = node.firstChild
        var seen = 0
        while (item != null && into.size < MAX_ENTRIES && seen++ < MAX_ENTRIES) {
            val page = runCatching { item.findDestinationPage(document) }.getOrNull()
            val title = item.title?.trim().orEmpty()
            if (page != null && title.isNotEmpty()) into += OutlineEntry(level, title, document.pages.indexOf(page) + 1)
            if (level < MAX_DEPTH) walk(document, item, level + 1, into)
            item = item.nextSibling
        }
    }

    private fun lines(document: PDDocument): Map<Int, List<StyledLine>> {
        val stripper = StyleStripper()
        val pages = mutableMapOf<Int, List<StyledLine>>()
        for (number in 1..minOf(document.numberOfPages, MAX_PAGES)) {
            stripper.startPage = number
            stripper.endPage = number
            stripper.lines.clear()
            stripper.getText(document)
            stripper.finishLine()
            if (stripper.lines.isNotEmpty()) pages[number] = stripper.lines.toList()
        }
        return pages
    }
}

private class StyleStripper : PDFTextStripper() {
    val lines = mutableListOf<StyledLine>()
    private val text = StringBuilder()
    private var size = 0f
    private var letters = 0
    private var bold = 0

    override fun writeString(
        text: String,
        textPositions: List<TextPosition>,
    ) {
        this.text.append(text)
        textPositions.forEach {
            size = maxOf(size, it.fontSizeInPt)
            letters++
            if (isBold(it)) bold++
        }
        super.writeString(text, textPositions)
    }

    override fun writeWordSeparator() {
        text.append(' ')
        super.writeWordSeparator()
    }

    override fun writeLineSeparator() {
        finishLine()
        super.writeLineSeparator()
    }

    /** A line counts as bold only when all of it is, so that a bold word in a sentence does not. */
    fun finishLine() {
        if (text.isNotBlank()) lines += StyledLine(text.toString().trim(), size, letters > 0 && bold == letters)
        text.clear()
        size = 0f
        letters = 0
        bold = 0
    }

    private fun isBold(position: TextPosition): Boolean {
        val font = position.font
        val weight = font.fontDescriptor?.fontWeight ?: 0f
        return weight >= BOLD_WEIGHT || font.name.orEmpty().contains("bold", ignoreCase = true)
    }
}
