package com.gru.app.core.database

import android.content.Context
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.SearchHit

/** Imported documents and their page text; no Room type crosses this boundary. */
interface DocumentStore {
    suspend fun insert(document: Document)

    suspend fun update(document: Document)

    /** Newest first. */
    suspend fun documents(): List<Document>

    suspend fun addPage(page: DocumentPage)

    suspend fun pages(documentId: String): List<DocumentPage>

    suspend fun clearPages(documentId: String)

    /** Puts [chunks] in place of the document's chunks and updates the search index with them. */
    suspend fun replaceChunks(
        documentId: String,
        chunks: List<DocumentChunk>,
    )

    suspend fun chunkCount(documentId: String): Int

    /** [match] is an FTS5 expression; only documents that are ready are searched. Best match first. */
    suspend fun search(
        match: String,
        documentId: String?,
        limit: Int,
    ): List<SearchHit>

    /** Removes the document, its pages and its chunks. */
    suspend fun delete(documentId: String)

    companion object {
        fun open(context: Context): DocumentStore = GruDatabase.shared(context).let { RoomDocumentStore(it.documents(), it.chunks()) }
    }
}

internal class RoomDocumentStore(
    private val dao: DocumentDao,
    private val chunkDao: ChunkDao,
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

    override suspend fun replaceChunks(
        documentId: String,
        chunks: List<DocumentChunk>,
    ) = chunkDao.replaceChunks(documentId, chunks.map { ChunkEntity(documentId, it.page, it.position, it.heading, it.text) })

    override suspend fun chunkCount(documentId: String): Int = chunkDao.chunkCount(documentId)

    override suspend fun search(
        match: String,
        documentId: String?,
        limit: Int,
    ): List<SearchHit> =
        chunkDao.search(match, documentId, limit).map {
            val chunk = DocumentChunk(it.documentId, it.page, it.position, it.heading, it.text)
            SearchHit(it.title, chunk, it.snippet, -it.weight)
        }

    private fun Document.toEntity() =
        DocumentEntity(id, title, sha256, sizeBytes, createdAt, createdAt, state.name, pageCount, textPages, error?.name)
}
