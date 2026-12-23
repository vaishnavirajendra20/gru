package com.gru.app.core.ingestion

import com.gru.app.core.common.AppResult
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentStructure
import com.gru.app.core.model.DocumentType
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea

/** Bumped when the rules start to see a document differently. */
const val STRUCTURE_PRODUCER = "rules@2"

/**
 * Works out a document's structure from its stored pages and original (plan Part 3.3), and keeps it beside them. No
 * model is used.
 */
class Structures(
    private val store: DocumentStore,
    private val files: FileStore,
    private val outliner: PdfOutliner,
) {
    /** The stored structure of the current version, built first for a document imported before there was any. */
    suspend fun of(document: Document): DocumentStructure = of(document.id, document.version, document.type)

    suspend fun of(
        documentId: String,
        version: Int,
        type: DocumentType,
    ): DocumentStructure = read(documentId, version) ?: build(documentId, version, type)

    suspend fun build(
        documentId: String,
        version: Int,
        type: DocumentType,
    ): DocumentStructure {
        val pages = store.pages(documentId, version)
        val original = DocumentFiles.originals(files, documentId, version, type).firstOrNull()
        val layout = original?.takeIf { type == DocumentType.PDF }?.let(outliner::layout) ?: PdfLayout()
        val blocks = pages.associate { it.number to store.blocks(documentId, it.number, version) }
        val headings = Headings.find(pages, layout, blocks)
        val sections = Headings.sections(headings, pages.size)
        val elements =
            Elements.find(pages, blocks, headings) { page, line ->
                headings.indexOfLast { it.page < page || (it.page == page && it.line <= line) }.takeIf { it >= 0 }
            }
        val built = DocumentStructure(sections, elements, Elements.concepts(elements), STRUCTURE_PRODUCER)
        write(DocumentFiles.structure(documentId, version), StructureFiles.structure(built))
        write(DocumentFiles.summary(documentId, version), StructureFiles.summary(built))
        return built
    }

    private fun read(
        documentId: String,
        version: Int,
    ): DocumentStructure? =
        runCatching {
            fun text(path: String) = files.resolve(StorageArea.DOCUMENTS, path).readText()
            StructureFiles
                .read(text(DocumentFiles.structure(documentId, version)), text(DocumentFiles.summary(documentId, version)))
                .takeIf { it.producer == STRUCTURE_PRODUCER }
        }.getOrNull()

    /** A failed write only means building again next time. */
    private fun write(
        path: String,
        text: String,
    ): Boolean = files.write(StorageArea.DOCUMENTS, path, text.byteInputStream()) is AppResult.Ok
}
