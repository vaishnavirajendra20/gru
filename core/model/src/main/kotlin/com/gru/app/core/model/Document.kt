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
