package com.gru.app.core.model

/** Where the student was in a document when it was last open. */
data class ReadingProgress(
    val documentId: String,
    val page: Int,
    val openedAt: Long,
)
