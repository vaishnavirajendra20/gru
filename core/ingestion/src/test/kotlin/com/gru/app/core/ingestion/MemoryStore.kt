package com.gru.app.core.ingestion

import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentVersion
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SearchHit

/** The store's contract in memory: pages per version, one job per document, a unique checksum. */
internal class MemoryStore :
    DocumentStore,
    ImportStore {
    val chunks = mutableMapOf<String, List<DocumentChunk>>()
    val saved = mutableMapOf<String, Document>()
    private val pages = mutableMapOf<Triple<String, Int, Int>, DocumentPage>()
    private val jobs = mutableMapOf<String, ImportJob>()
    private val versions = mutableListOf<DocumentVersion>()

    override suspend fun insert(document: Document) = update(document)

    override suspend fun update(document: Document) {
        check(saved.values.none { it.id != document.id && it.sha256 == document.sha256 }) { "checksum not unique" }
        saved[document.id] = document
    }

    override suspend fun documents() = saved.values.toList()

    override suspend fun addPage(
        page: DocumentPage,
        version: Int,
        blocks: List<PageBlock>,
    ) {
        pages[Triple(page.documentId, version, page.number)] = page
        found[Triple(page.documentId, version, page.number)] = blocks
    }

    override suspend fun pages(
        documentId: String,
        version: Int?,
    ): List<DocumentPage> {
        val wanted = version ?: saved[documentId]?.version
        return pages
            .filterKeys { it.first == documentId && it.second == wanted }
            .values
            .sortedBy { it.number }
    }

    private val found = mutableMapOf<Triple<String, Int, Int>, List<PageBlock>>()

    override suspend fun blocks(
        documentId: String,
        page: Int,
        version: Int?,
    ) = found[Triple(documentId, version ?: saved.getValue(documentId).version, page)].orEmpty()

    override suspend fun clearPages(
        documentId: String,
        version: Int?,
    ) {
        pages.keys.removeAll { it.first == documentId && (version == null || it.second == version) }
    }

    override suspend fun jobs() = jobs.values.toList()

    override suspend fun saveJob(job: ImportJob) {
        jobs[job.documentId] = job
    }

    override suspend fun deleteJob(documentId: String) {
        jobs.remove(documentId)
    }

    override suspend fun addVersion(version: DocumentVersion) {
        versions.removeAll { it.documentId == version.documentId && it.number == version.number }
        versions += version
    }

    override suspend fun versions(documentId: String) = versions.filter { it.documentId == documentId }

    override suspend fun replaceChunks(
        documentId: String,
        chunks: List<DocumentChunk>,
    ) {
        this.chunks[documentId] = chunks
    }

    override suspend fun chunkCount(documentId: String) = chunks[documentId]?.size ?: 0

    override suspend fun search(
        match: String,
        filter: SearchFilter,
        limit: Int,
    ) = emptyList<SearchHit>()

    override suspend fun delete(documentId: String) {
        saved.remove(documentId)
        chunks.remove(documentId)
        jobs.remove(documentId)
        versions.removeAll { it.documentId == documentId }
        clearPages(documentId)
    }
}
