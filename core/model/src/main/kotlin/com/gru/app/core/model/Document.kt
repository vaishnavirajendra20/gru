package com.gru.app.core.model

enum class DocumentState { IMPORTING, READY, FAILED }

/** What kind of file was imported. A scan from the camera is [IMAGE] with several pages. */
enum class DocumentType { PDF, IMAGE, TEXT, MARKDOWN, DOCX, SLIDES }

/** The steps of an import, in order (plan T3.1.1). The stored step is the one to run next. */
enum class ImportStage { VALIDATE, COPY, HASH, DETECT, PARSE, STRUCTURE, CHUNK, EMBED, INDEX, VERIFY, COMPLETE }

/**
 * One unfinished import, saved after every step so that it resumes after the process dies. [version] is the version
 * being built: 1 for a new file, higher when a changed file replaces an earlier one. [sources] are URIs, one per
 * page for images and one file otherwise. A job with an [error] waits for the student.
 */
data class ImportJob(
    val documentId: String,
    val version: Int,
    val name: String,
    val sources: List<String>,
    val stage: ImportStage = ImportStage.VALIDATE,
    val type: DocumentType = DocumentType.PDF,
    val page: Int = 0,
    val total: Int = 0,
    val attempt: Int = 0,
    val sha256: String = "",
    val sizeBytes: Long = 0,
    val error: AppError? = null,
)

/** A finished import of a document. */
data class DocumentVersion(
    val documentId: String,
    val number: Int,
    val sha256: String,
    val sizeBytes: Long,
    val parserVersion: String,
    val chunkerVersion: String,
    val pageCount: Int,
    val createdAt: Long,
)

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
    val type: DocumentType = DocumentType.PDF,
    /** The version whose pages and file are current. */
    val version: Int = 1,
    /** Pages whose text may be wrong or is missing, see [DocumentPage.doubtful]. */
    val doubtfulPages: Int = 0,
)

/** Where a page's text came from. [NONE] is a picture of a page that could not be read. */
enum class PageSource { EMBEDDED, OCR, NONE }

/** Recognised text the reader is less sure of than this is flagged to the student (set from the seed pages, D-037). */
const val DOUBTFUL_CONFIDENCE = 0.95f

/** [number] starts at 1, as printed viewers count. [confidence] is null unless the text was recognised. */
data class DocumentPage(
    val documentId: String,
    val number: Int,
    val text: String,
    val source: PageSource = PageSource.EMBEDDED,
    val confidence: Float? = null,
) {
    val doubtful: Boolean get() = source == PageSource.NONE || (confidence ?: 1f) < DOUBTFUL_CONFIDENCE
}

/** [LINE] is one recognised line of a scanned page, kept in reading order so that its text can be selected. */
enum class BlockType { FORMULA, TABLE, LINE }

/**
 * A part of a page that plain text does not carry well (plan T3.2.5, T3.2.6). [text] is a best effort; a table has
 * one line per row and a tab between cells. The box is in fractions of the page, top left first, so the picture of
 * the block can be cut from the stored original at any size.
 */
data class PageBlock(
    val type: BlockType,
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    /** A formula block read from a picture of the page, as LaTeX; null otherwise. */
    val latex: String? = null,
)

/**
 * A piece of one page, small enough to give to the model (plan T3.4.3). [position] orders the chunks of a document.
 * [id] stays the same while the text, page and section do. [confidence] is the page's, null unless it was recognised.
 */
data class DocumentChunk(
    val documentId: String,
    val page: Int,
    val position: Int,
    val heading: String?,
    val text: String,
    val id: String = "",
    val version: Int = 1,
    val sectionId: Int? = null,
    /** The headings above the chunk, outermost first, joined by " > ". */
    val sectionPath: String = "",
    val type: ElementType = ElementType.PARAGRAPH,
    val confidence: Float? = null,
    val previousId: String? = null,
    val nextId: String? = null,
    val contentHash: String = "",
    val parserVersion: String = "",
    val chunkerVersion: String = "",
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
