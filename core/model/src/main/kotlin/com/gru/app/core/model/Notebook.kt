package com.gru.app.core.model

/** What is printed behind a notebook page (plan T4.6.1). */
enum class PageTemplate { BLANK, LINED, DOTTED, GRID }

/**
 * What a part of a page is. [TEXT], [IMAGE] and [INK] (a drawing, see [InkSheet]) are the student's own; [EXCERPT] is
 * copied from one of their files and [AI] was written by the model, and both are shown as such and cannot be edited
 * (plan T4.6.2). Diagrams (Stage 9) add a kind of their own.
 */
enum class BlockKind { TEXT, IMAGE, EXCERPT, AI, INK }

/** Where in the library a block came from. [documentId] is null once that file has been removed. */
data class SourceLink(
    val documentId: String?,
    val page: Int,
    val annotationId: String? = null,
)

/** The names under which words dragged out of a document say where they are from (plan T4.8.2). */
object NoteDrag {
    const val DOCUMENT = "com.gru.app.documentId"
    const val PAGE = "com.gru.app.page"
}

/** [folderId] is a folder of the library, which holds notebooks as well as files. */
data class Notebook(
    val id: String,
    val name: String,
    val folderId: String? = null,
)

data class NotePage(
    val id: String,
    val notebookId: String,
    val position: Int,
    val title: String = "",
    val template: PageTemplate = PageTemplate.BLANK,
)

data class NoteBlock(
    val id: String,
    val pageId: String,
    val position: Int,
    val kind: BlockKind,
    val text: String = "",
    /** The file of an [BlockKind.IMAGE] picture or [BlockKind.INK] drawing, inside the notebooks folder. */
    val image: String? = null,
    val link: SourceLink? = null,
)

/** A page as it was at [takenAt]. */
data class NoteSnapshot(
    val id: Long,
    val takenAt: Long,
    val blocks: List<NoteBlock>,
)

/** A page found by a search; [words] is the block that matched, empty when the title did. */
data class NoteHit(
    val notebookId: String,
    val notebookName: String,
    val pageId: String,
    val pageTitle: String,
    val position: Int,
    val words: String,
)
