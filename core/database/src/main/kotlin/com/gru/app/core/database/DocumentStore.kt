package com.gru.app.core.database

import android.content.Context
import com.gru.app.core.model.AppError
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.DocumentVersion
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ImportStage
import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.PageSource
import com.gru.app.core.model.SearchHit

/** Unfinished imports and finished versions (Part 3.1). Removing a document removes both. */
interface ImportStore {
    suspend fun jobs(): List<ImportJob>

    suspend fun saveJob(job: ImportJob)

    suspend fun deleteJob(documentId: String)

    suspend fun addVersion(version: DocumentVersion)

    suspend fun versions(documentId: String): List<DocumentVersion>

    companion object {
        fun open(context: Context): ImportStore = RoomImportStore(GruDatabase.shared(context).imports())
    }
}

/** Imported documents and their page text; no Room type crosses this boundary. */
interface DocumentStore {
    suspend fun insert(document: Document)

    suspend fun update(document: Document)

    /** Newest first. */
    suspend fun documents(): List<Document>

    /** Adds the page and its blocks, or puts them in place of those with the same number. */
    suspend fun addPage(
        page: DocumentPage,
        version: Int = 1,
        blocks: List<PageBlock> = emptyList(),
    )

    /** A null [version] means the current one. */
    suspend fun pages(
        documentId: String,
        version: Int? = null,
    ): List<DocumentPage>

    /** Formulas and tables found on a page; a null [version] means the current one. */
    suspend fun blocks(
        documentId: String,
        page: Int,
        version: Int? = null,
    ): List<PageBlock>

    /** A null [version] removes the pages and blocks of every version. */
    suspend fun clearPages(
        documentId: String,
        version: Int? = null,
    )

    /**
     * Puts [chunks] in place of the document's chunks and updates the search index with them. Unchanged chunks keep
     * their identity.
     */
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
                type = DocumentType.valueOf(it.type),
                version = it.version,
                doubtfulPages = it.doubtfulPages,
            )
        }

    override suspend fun addPage(
        page: DocumentPage,
        version: Int,
        blocks: List<PageBlock>,
    ) {
        dao.insert(DocumentPageEntity(page.documentId, version, page.number, page.text, page.source.name, page.confidence))
        dao.deletePageBlocks(page.documentId, version, page.number)
        dao.insert(
            blocks.mapIndexed { i, b ->
                PageBlockEntity(page.documentId, version, page.number, i, b.type.name, b.text, b.left, b.top, b.right, b.bottom)
            },
        )
    }

    override suspend fun pages(
        documentId: String,
        version: Int?,
    ): List<DocumentPage> =
        dao.pages(documentId, version).map {
            DocumentPage(it.documentId, it.number, it.text, PageSource.valueOf(it.source), it.confidence)
        }

    override suspend fun blocks(
        documentId: String,
        page: Int,
        version: Int?,
    ): List<PageBlock> =
        dao.blocks(documentId, page, version).map {
            PageBlock(BlockType.valueOf(it.type), it.text, it.boxLeft, it.boxTop, it.boxRight, it.boxBottom)
        }

    override suspend fun clearPages(
        documentId: String,
        version: Int?,
    ) {
        dao.deletePages(documentId, version)
        dao.deleteBlocks(documentId, version)
    }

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
}

private fun Document.toEntity() =
    DocumentEntity(
        id,
        title,
        sha256,
        sizeBytes,
        createdAt,
        createdAt,
        state.name,
        pageCount,
        textPages,
        error?.name,
        type.name,
        version,
        doubtfulPages,
    )

internal class RoomImportStore(
    private val importDao: ImportDao,
) : ImportStore {
    override suspend fun jobs(): List<ImportJob> =
        importDao.jobs().map {
            ImportJob(
                documentId = it.documentId,
                version = it.version,
                name = it.name,
                sources = it.sources.lines().filter(String::isNotEmpty),
                stage = ImportStage.valueOf(it.stage),
                type = DocumentType.valueOf(it.type),
                page = it.page,
                total = it.total,
                attempt = it.attempt,
                sha256 = it.sha256,
                sizeBytes = it.sizeBytes,
                error = it.error?.let(AppError::valueOf),
            )
        }

    override suspend fun saveJob(job: ImportJob) =
        with(job) {
            importDao.save(
                IndexJobEntity(
                    documentId,
                    version,
                    name,
                    sources.joinToString("\n"),
                    stage.name,
                    type.name,
                    page,
                    total,
                    attempt,
                    sha256,
                    sizeBytes,
                    error?.name,
                ),
            )
        }

    override suspend fun deleteJob(documentId: String) = importDao.deleteJob(documentId)

    override suspend fun addVersion(version: DocumentVersion) =
        with(version) {
            importDao.add(
                DocumentVersionEntity(documentId, number, sha256, sizeBytes, parserVersion, chunkerVersion, pageCount, createdAt),
            )
        }

    override suspend fun versions(documentId: String): List<DocumentVersion> =
        importDao.versions(documentId).map {
            with(it) {
                DocumentVersion(documentId, number, sha256, sizeBytes, parserVersion, chunkerVersion, pageCount, createdAt)
            }
        }
}
