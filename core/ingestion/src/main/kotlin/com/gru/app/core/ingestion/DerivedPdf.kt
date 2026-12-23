package com.gru.app.core.ingestion

import com.gru.app.core.model.DocumentType
import java.io.File
import java.io.OutputStream

/** Draws the PDF the reader shows for a file that is not a PDF: page n of it is page n of the text. */
fun interface DerivedPdf {
    fun write(
        type: DocumentType,
        originals: List<File>,
        pages: List<String>,
        out: OutputStream,
    )
}
