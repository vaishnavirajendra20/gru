package com.gru.app.core.ingestion

import com.gru.app.core.model.PageBox
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import java.io.IOException

private const val MEMORY_BYTES = 16L * 1024 * 1024

// Text positions give the baseline and the height of a small letter; these widen that to cover whole letters.
private const val ABOVE = 1.5f
private const val BELOW = 0.5f

/** Where a passage is printed, read with the same text reader that made the chunks, so the order matches. */
object PdfPassageLocator {
    /** [page] starts at 1. Empty when the file cannot be read or the passage is not found. Call off the main thread. */
    fun locate(
        file: File,
        page: Int,
        passage: String,
    ): List<PageBox> = PassageMatch.boxes(chars(file, page), passage)

    /** The page's characters in reading order, with unprinted spaces and line breaks marked [NO_BOX]. */
    @Suppress("TooGenericExceptionCaught") // a damaged file makes the parser throw all kinds of runtime errors
    fun chars(
        file: File,
        page: Int,
    ): List<PageChar> =
        try {
            PDDocument.load(file, MemoryUsageSetting.setupMixed(MEMORY_BYTES)).use {
                Reader().read(it, page)
            }
        } catch (ignored: IOException) {
            emptyList()
        } catch (ignored: RuntimeException) {
            emptyList()
        }

    private class Reader : PDFTextStripper() {
        private val chars = mutableListOf<PageChar>()

        fun read(
            document: PDDocument,
            page: Int,
        ): List<PageChar> {
            startPage = page
            endPage = page
            getText(document)
            return chars
        }

        override fun writeWordSeparator() {
            chars += PageChar(" ", NO_BOX)
        }

        override fun writeLineSeparator() {
            chars += PageChar("\n", NO_BOX)
        }

        override fun writeString(
            text: String,
            textPositions: MutableList<TextPosition>,
        ) {
            for (position in textPositions) {
                val width = position.pageWidth
                val height = position.pageHeight
                val box =
                    PageBox(
                        position.xDirAdj / width,
                        (position.yDirAdj - position.heightDir * ABOVE) / height,
                        (position.xDirAdj + position.widthDirAdj) / width,
                        (position.yDirAdj + position.heightDir * BELOW) / height,
                    )
                chars += PageChar(position.unicode.orEmpty(), box)
            }
        }
    }
}
