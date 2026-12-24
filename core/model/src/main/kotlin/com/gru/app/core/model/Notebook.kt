package com.gru.app.core.model

/** What is printed behind a notebook page (plan T4.6.1). */
enum class PageTemplate { BLANK, LINED, GRID }

/**
 * What a part of a page is. [TEXT] and [IMAGE] are the student's own; [EXCERPT] is copied from one of their files and
 * [AI] was written by the model, and both are shown as such and cannot be edited (plan T4.6.2). Ink (Part 4.7) and
 * diagrams (Stage 9) add kinds of their own.
 */
enum class BlockKind { TEXT, IMAGE, EXCERPT, AI }

/** Where in the library a block came from. [documentId] is null once that file has been removed. */
data class SourceLink(
    val documentId: String?,
    val page: Int,
    val annotationId: String? = null,
)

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
    /** The file holding the picture of an [BlockKind.IMAGE] block, inside the notebooks folder. */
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
