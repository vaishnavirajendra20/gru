package com.gru.app.core.ingestion

import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentType
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import java.io.File

/**
 * Where a document's files are, under `documents/<id>/`. The original is written once and never changed; a changed
 * file becomes a new version beside it. Everything that is not a PDF also has a derived PDF for the reader.
 */
object DocumentFiles {
    private fun suffix(version: Int) = if (version == 1) "" else "-v$version"

    /** The path of page [index] (from 1) of the original. Only images have more than one. */
    fun original(
        id: String,
        version: Int,
        type: DocumentType,
        index: Int = 1,
    ): String =
        when (type) {
            DocumentType.PDF -> "$id/original${suffix(version)}.pdf"
            DocumentType.IMAGE -> "$id/original${suffix(version)}/$index.img"
            DocumentType.TEXT -> "$id/original${suffix(version)}.txt"
            DocumentType.MARKDOWN -> "$id/original${suffix(version)}.md"
            DocumentType.DOCX -> "$id/original${suffix(version)}.docx"
            DocumentType.SLIDES -> "$id/original${suffix(version)}.pptx"
        }

    fun derived(
        id: String,
        version: Int,
    ): String = "$id/reader${suffix(version)}.pdf"

    fun structure(
        id: String,
        version: Int,
    ): String = "$id/structure${suffix(version)}.json"

    fun summary(
        id: String,
        version: Int,
    ): String = "$id/document_summary${suffix(version)}.json"

    /** The stored originals of a version, in page order. */
    fun originals(
        files: FileStore,
        id: String,
        version: Int,
        type: DocumentType,
    ): List<File> =
        generateSequence(1) { it + 1 }
            .take(if (type == DocumentType.IMAGE) Int.MAX_VALUE else 1)
            .map { files.resolve(StorageArea.DOCUMENTS, original(id, version, type, it)) }
            .takeWhile(File::isFile)
            .toList()

    fun delete(
        files: FileStore,
        id: String,
        version: Int,
    ) {
        DocumentType.entries.forEach {
            val path = original(id, version, it).removeSuffix("/1.img")
            files.delete(StorageArea.DOCUMENTS, path)
        }
        files.delete(StorageArea.DOCUMENTS, derived(id, version))
        files.delete(StorageArea.DOCUMENTS, structure(id, version))
        files.delete(StorageArea.DOCUMENTS, summary(id, version))
    }
}

/** The PDF the reader shows: the original itself, or the one derived from it. */
fun FileStore.readerPdf(document: Document): File {
    val path =
        if (document.type == DocumentType.PDF) {
            DocumentFiles.original(document.id, document.version, document.type)
        } else {
            DocumentFiles.derived(document.id, document.version)
        }
    return resolve(StorageArea.DOCUMENTS, path)
}
