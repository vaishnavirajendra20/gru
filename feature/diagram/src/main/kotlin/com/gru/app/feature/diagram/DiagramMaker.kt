package com.gru.app.feature.diagram

import com.gru.app.core.aiapi.WritingModel
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.diagram.Builders
import com.gru.app.core.diagram.Built
import com.gru.app.core.diagram.DiagramStore
import com.gru.app.core.diagram.Extractor
import com.gru.app.core.diagram.ModelLinks
import com.gru.app.core.diagram.Passage
import com.gru.app.core.diagram.problems
import com.gru.app.core.diagram.with
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.reliability.StructuredGenerator
import javax.inject.Inject

private const val MOST_PASSAGES = 400

/** What to draw, and from where. Pages are inclusive; null means the whole file. */
data class Wanted(
    val documentId: String,
    val type: DiagramType,
    val firstPage: Int? = null,
    val lastPage: Int? = null,
    val compare: Pair<String, String>? = null,
    val askModel: Boolean = false,
)

/** Makes a diagram from a file and saves it; null when those pages hold nothing that can be drawn that way. */
class DiagramMaker
    @Inject
    constructor(
        private val documents: DocumentStore,
        private val chunks: ChunkContext,
        private val store: DiagramStore,
        private val generator: StructuredGenerator,
        private val writer: WritingModel,
        private val ids: IdGenerator,
    ) {
        suspend fun make(wanted: Wanted): Built? {
            val title = documents.documents().find { it.id == wanted.documentId }?.title ?: return null
            val passages = read(wanted)
            if (passages.isEmpty()) return null
            var extraction = Extractor.read(passages)
            if (wanted.askModel) {
                extraction = extraction.with(writer.use { ModelLinks(generator).read(passages) })
            }
            val known = passages.map { it.chunkId }.toSet()
            val built =
                Builders
                    .build(wanted.type, title, passages, extraction, wanted.compare)
                    ?.takeIf { problems(it.diagram, known).isEmpty() }
            return built?.let { keep(it, wanted.documentId) }
        }

        private suspend fun read(wanted: Wanted): List<Passage> {
            val pages = (wanted.firstPage ?: 1)..(wanted.lastPage ?: Int.MAX_VALUE)
            return chunks
                .passages(SearchFilter(documents = setOf(wanted.documentId), pages = pages), MOST_PASSAGES)
                .map { hit ->
                    val headings =
                        hit.chunk.sectionPath
                            .split(" > ")
                            .filter { it.isNotBlank() }
                    Passage(wanted.documentId, hit.chunk.page, hit.chunk.id, hit.chunk.text, headings)
                }
        }

        private fun keep(
            built: Built,
            documentId: String,
        ): Built {
            val now = System.currentTimeMillis()
            val diagram =
                built.diagram.copy(id = ids.newId(), documentId = documentId, createdAtEpochMs = now, updatedAtEpochMs = now)
            store.save(diagram)
            return built.copy(diagram = diagram)
        }
    }
