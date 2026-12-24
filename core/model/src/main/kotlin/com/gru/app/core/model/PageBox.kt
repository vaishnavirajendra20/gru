package com.gru.app.core.model

/** A rectangle on a page, each side as a fraction of the page's width or height, from the top left. */
data class PageBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** A page the student marked to come back to. */
data class Bookmark(
    val documentId: String,
    val page: Int,
    val createdAt: Long,
)
