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
