package com.gru.app.core.model

/** [NOTE] is a note written on words the student had not highlighted first. Bookmarks are whole pages, see [Bookmark]. */
enum class AnnotationType { HIGHLIGHT, UNDERLINE, NOTE }

enum class HighlightColour { YELLOW, GREEN, BLUE, PINK }

// A touch this far outside a line, as a share of the page, still picks it.
private const val TOUCH_REACH = 0.005f

/**
 * A mark the student made on words of a document (plan T4.4.1). It is kept apart from the file, which is never
 * changed. [boxes] are shares of the page, so they are right at any zoom or screen size.
 *
 * [version] is the document version that [page] and [boxes] belong to. When the file is replaced and the words cannot
 * be found again, the annotation keeps the old version and is shown as not found (plan T4.4.3).
 * [before] and [after] are the characters around the words, without spaces and in lower case, to tell apart the same
 * words printed twice.
 */
data class PageAnnotation(
    val id: String,
    val documentId: String,
    val version: Int,
    val page: Int,
    val type: AnnotationType,
    val colour: HighlightColour,
    val boxes: List<PageBox>,
    val text: String,
    val before: String = "",
    val after: String = "",
    val note: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = createdAt,
) {
    /** Whether a point of the page, in shares of it, is on the marked words. */
    fun contains(
        x: Float,
        y: Float,
    ): Boolean =
        boxes.any {
            x >= it.left - TOUCH_REACH && x <= it.right + TOUCH_REACH && y >= it.top - TOUCH_REACH && y <= it.bottom + TOUCH_REACH
        }
}
