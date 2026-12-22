package com.gru.app.core.database

import android.content.Context
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState

/** Imported documents and their page text; no Room type crosses this boundary. */
interface DocumentStore {
    suspend fun insert(document: Document)

    suspend fun update(document: Document)

    /** Newest first. */
    suspend fun documents(): List<Document>

    suspend fun addPage(page: DocumentPage)

    suspend fun pages(documentId: String): List<DocumentPage>

    suspend fun clearPages(documentId: String)

    /** Removes the document and its pages. */
    suspend fun delete(documentId: String)

    companion object {
        fun open(context: Context): DocumentStore = RoomDocumentStore(GruDatabase.shared(context).documents())
    }
}

internal class RoomDocumentStore(
    private val dao: DocumentDao,
) : DocumentStore {
    override suspend fun insert(document: Document) = dao.insert(document.toEntity())

    override suspend fun update(document: Document) = dao.update(document.toEntity())

    override suspend fun documents(): List<Document> =
        dao.documents().map {
            Document(
                id = it.id,
                title = it.title,
                sha256 = it.sha256,
                sizeBytes = it.sizeBytes,
                createdAt = it.createdAt,
                state = DocumentState.valueOf(it.state),
                pageCount = it.pageCount,
                textPages = it.textPages,
                error = it.error?.let(AppError::valueOf),
            )
        }

    override suspend fun addPage(page: DocumentPage) = dao.insert(DocumentPageEntity(page.documentId, page.number, page.text))

    override suspend fun pages(documentId: String): List<DocumentPage> =
        dao.pages(documentId).map { DocumentPage(it.documentId, it.number, it.text) }

    override suspend fun clearPages(documentId: String) = dao.deletePages(documentId)

    override suspend fun delete(documentId: String) = dao.delete(documentId)

    private fun Document.toEntity() =
        DocumentEntity(id, title, sha256, sizeBytes, createdAt, createdAt, state.name, pageCount, textPages, error?.name)
}
