package com.gru.app.core.ingestion

import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentType

/** Cuts stored documents into chunks and saves them. */
internal class Chunking(
    private val store: DocumentStore,
    private val jobs: ImportStore,
    private val structures: Structures,
    private val chunker: Chunker,
) {
    suspend fun chunk(
        documentId: String,
        version: Int,
        type: DocumentType,
        parserVersion: String,
    ) {
        val pages = store.pages(documentId, version)
        val structure = structures.of(documentId, version, type)
        store.replaceChunks(documentId, chunker.chunk(pages, structure, version, parserVersion))
    }

    /** Cuts a ready document again when it has no chunks, or they were made another way. */
    suspend fun upToDate(document: Document) {
        val made = jobs.versions(document.id).lastOrNull { it.number == document.version }
        val current = made == null || made.chunkerVersion == CHUNKER_VERSION
        if (current && store.chunkCount(document.id) > 0) return
        chunk(document.id, document.version, document.type, made?.parserVersion.orEmpty())
        made?.let { jobs.addVersion(it.copy(chunkerVersion = CHUNKER_VERSION)) }
    }
}
