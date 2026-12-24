package com.gru.app.core.ingestion

import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Document
import com.gru.app.core.model.PageSource
import java.io.File

/**
 * The characters of one page of the current version of [document]. Recognised pages use the lines saved when the file
 * was imported; others are read from [readerPdf]. Call off the main thread.
 */
suspend fun readPageText(
    store: DocumentStore,
    document: Document,
    page: Int,
    readerPdf: File?,
    chars: (File, Int) -> List<PageChar> = PdfPassageLocator::chars,
): PageText {
    val scanned = store.pages(document.id, document.version).any { it.number == page && it.source == PageSource.OCR }
    if (scanned) return PageText.ofLines(store.blocks(document.id, page, document.version).filter { it.type == BlockType.LINE })
    return PageText(readerPdf?.let { chars(it, page) }.orEmpty())
}
