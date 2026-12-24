package com.gru.app.core.model

/** Where the student was in a document when it was last open. */
data class ReadingProgress(
    val documentId: String,
    val page: Int,
    val openedAt: Long,
    /** How far down [page] the top of the screen was, as a share of the page's height. */
    val scroll: Float = 0f,
    /** Time the document has been on screen. Saving a place does not change it. */
    val seconds: Long = 0,
)
