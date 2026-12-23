package com.gru.app.core.ingestion

import com.gru.app.core.model.AppError
import java.io.File

/** Reads the text of a PDF page by page. Behind an interface because the library choice is interim (D-029). */
fun interface PdfTextExtractor {
    /** Calls [onPage] for pages [fromPage] to the total, in order. Returns null when all of them were read. */
    suspend fun extract(
        file: File,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError?
}
