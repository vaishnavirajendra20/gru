package com.gru.app.feature.library

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import com.gru.app.core.ingestion.ImportRequest

/** What the file picker offers. Markdown files often carry no type of their own, hence all text. */
internal val PICKABLE =
    arrayOf(
        "application/pdf",
        "image/jpeg",
        "image/png",
        "image/webp",
        "text/*",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    )

private val EXTENSIONS = setOf("pdf", "jpg", "jpeg", "png", "webp", "txt", "md", "markdown", "docx", "pptx")
internal const val MAX_FOLDER_FILES = 200

/** Keeps the right to read [uri], so that an import can finish after the app is closed. */
internal fun ContentResolver.keep(uri: Uri) {
    // Not every provider grants a lasting right; the import then has to finish while the app runs.
    runCatching { takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

/** The request for one chosen file; [fallback] names a file whose provider gives no name. */
internal fun ContentResolver.request(
    uri: Uri,
    fallback: String,
): ImportRequest {
    keep(uri)
    val name =
        runCatching {
            query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
    return ImportRequest(name?.takeIf(String::isNotBlank) ?: fallback, listOf(uri.toString()))
}

/** The importable files in a chosen folder and the folders inside it, at most [MAX_FOLDER_FILES]. */
internal fun ContentResolver.filesIn(tree: Uri): List<ImportRequest> {
    keep(tree)
    val found = mutableListOf<ImportRequest>()
    val folders = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree)))
    val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
    while (folders.isNotEmpty() && found.size < MAX_FOLDER_FILES) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folders.removeFirst())
        query(children, columns, null, null, null)?.use {
            while (it.moveToNext() && found.size < MAX_FOLDER_FILES) {
                val id = it.getString(0)
                val name = it.getString(1).orEmpty()
                if (it.getString(2) == Document.MIME_TYPE_DIR) {
                    folders.add(id)
                } else if (name.substringAfterLast('.', "").lowercase() in EXTENSIONS) {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    found += ImportRequest(name, listOf(uri.toString()))
                }
            }
        }
    }
    return found
}
