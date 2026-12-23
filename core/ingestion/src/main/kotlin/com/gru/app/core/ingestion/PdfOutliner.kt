package com.gru.app.core.ingestion

import java.io.File

/** A bookmark of a PDF. [level] starts at 1. */
data class OutlineEntry(
    val level: Int,
    val title: String,
    val page: Int,
)

/** A printed line and how it looks. */
data class StyledLine(
    val text: String,
    val size: Float,
    val bold: Boolean,
)

/** What a PDF says about its own structure. [lines] is keyed by page number; a page without text has no entry. */
data class PdfLayout(
    val outline: List<OutlineEntry> = emptyList(),
    val lines: Map<Int, List<StyledLine>> = emptyMap(),
)

fun interface PdfOutliner {
    /** A file that cannot be followed gives what could be read, never an error. */
    fun layout(file: File): PdfLayout
}
