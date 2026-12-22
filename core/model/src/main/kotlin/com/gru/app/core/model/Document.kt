package com.gru.app.core.model

enum class DocumentState { IMPORTING, READY, FAILED }

/** A file the student imported. [textPages] is how many of [pageCount] pages had any text; a scan has none. */
data class Document(
    val id: String,
    val title: String,
    val sha256: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val state: DocumentState = DocumentState.IMPORTING,
    val pageCount: Int = 0,
    val textPages: Int = 0,
    val error: AppError? = null,
)

/** [number] starts at 1, as printed viewers count. */
data class DocumentPage(
    val documentId: String,
    val number: Int,
    val text: String,
)

/** A piece of one page, small enough to give to the model. [position] orders the chunks of a document. */
data class DocumentChunk(
    val documentId: String,
    val page: Int,
    val position: Int,
    val heading: String?,
    val text: String,
)

/** Ends of a matched word inside [SearchHit.snippet]. */
const val MATCH_START = '\u0002'
const val MATCH_END = '\u0003'

/** A chunk that matched a search; a larger [score] is a better match. */
data class SearchHit(
    val documentTitle: String,
    val chunk: DocumentChunk,
    val snippet: String,
    val score: Double,
)
