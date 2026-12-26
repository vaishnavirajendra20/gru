package com.gru.app.core.learning

import com.gru.app.core.database.AttemptStore
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LearningStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.TestStore
import com.gru.app.core.diagram.Extractor
import com.gru.app.core.diagram.Passage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.Role
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.StrategyOutcome
import com.gru.app.core.model.StudyConcept

private const val MOST_PASSAGES = 2000

/** Where what the student does is read from. */
class Records(
    val documents: DocumentStore,
    val chunks: ChunkContext,
    val feed: LibraryFeed,
    val conversations: ConversationStore,
    val attempts: AttemptStore,
    val tests: TestStore,
)

/**
 * Keeps the learning record up to date with what the student has done (Stage 10). It can be run at any time: what was
 * already noted is not noted twice, and what the student removed stays removed.
 */
class Learning(
    private val records: Records,
    val store: LearningStore,
) {
    suspend fun refresh() {
        records.documents.documents().filter { it.state == DocumentState.READY }.forEach { document ->
            val gathered = Concepts.gather(Extractor.read(passages(document.id)))
            store.addConcepts(gathered.concepts, gathered.sources)
            store.addLinks(gathered.links)
        }
        val concepts = store.concepts()
        store.addLinks(guessedPrerequisites(concepts, store.sources(), store.links().filterNot { it.removed }))
        store.addEvidence(reading() + asked(concepts) + worked(concepts) + tested(concepts))
        store.addItems(cards(concepts, System.currentTimeMillis()))
    }

    /** What the record as it stands says about answering [text]; it is not brought up to date here, to stay quick. */
    suspend fun personal(
        text: String,
        documentId: String,
        outcomes: List<StrategyOutcome>,
    ): Personal {
        val concepts = store.concepts()
        val evidence = store.evidence()
        val topics = Profile.topics(concepts, evidence, System.currentTimeMillis())
        return personalise(text, documentId, topics, mistakeHistory(concepts, evidence), outcomes)
    }

    /** The files the student has, by id, for naming where a sentence is from. */
    suspend fun titles(): Map<String, String> = records.documents.documents().associate { it.id to it.title }

    /** The student's choice of file for a topic. Its card takes that file's sentence unless the student rewrote it. */
    suspend fun prefer(
        conceptId: String,
        documentId: String,
    ) {
        store.prefer(conceptId, documentId)
        val said = store.sources().filter { it.conceptId == conceptId && it.defines }
        val chosen = said.firstOrNull { it.documentId == documentId } ?: return
        store
            .items()
            .firstOrNull { it.id == "concept:$conceptId" && it.back in said.map { source -> source.quote } }
            ?.let { store.save(it.copy(back = chosen.quote, documentId = documentId)) }
    }

    /** A practice test from the record as it now stands; null when there is nothing to ask about. */
    suspend fun practice(now: Long): PracticePlan? {
        refresh()
        val concepts = store.concepts()
        val evidence = store.evidence()
        val recommendations =
            Recommender.recommend(
                Profile.topics(concepts, evidence, now),
                mistakeHistory(concepts, evidence),
                ConceptGraph(store.links()),
                store.goals(),
                now,
            )
        return Practice.plan(recommendations, store.sources(), now)
    }

    /** New things to come back to; one already there, changed or dismissed stays as it is. */
    private suspend fun cards(
        concepts: List<StudyConcept>,
        now: Long,
    ): List<RevisionItem> {
        val topics = Profile.topics(concepts, store.evidence(), now)
        val missed =
            records.tests.tests().flatMap { test ->
                records.tests.attempts(test.id).flatMap { Cards.fromMistakes(topics, test, it, now) }
            }
        return Cards.fromConcepts(topics, store.sources(), now) + missed
    }

    private suspend fun passages(documentId: String): List<Passage> =
        records.chunks.passages(SearchFilter(documents = setOf(documentId)), MOST_PASSAGES).map { hit ->
            val chunk = hit.chunk
            val headings = chunk.sectionPath.split(" > ").filter(String::isNotBlank)
            Passage(documentId, chunk.page, chunk.id, chunk.text, headings.ifEmpty { listOfNotNull(chunk.heading) })
        }

    private suspend fun reading(): List<Evidence> {
        val sources = store.sources()
        return records.documents.documents().flatMap { document ->
            val place = records.feed.progressOf(document.id) ?: return@flatMap emptyList()
            Collector.read(sources, document.id, place.page, place.openedAt)
        }
    }

    private suspend fun asked(concepts: List<StudyConcept>): List<Evidence> =
        records.conversations.conversations().flatMap { chat ->
            records.conversations.messages(chat.id).filter { it.role == Role.USER }.flatMap {
                Collector.asked(concepts, it.id, it.text, chat.documentId, chat.updatedAt)
            }
        }

    private suspend fun worked(concepts: List<StudyConcept>) = records.attempts.all().flatMap { Collector.tutor(concepts, it) }

    private suspend fun tested(concepts: List<StudyConcept>) =
        records.tests.tests().flatMap { test ->
            records.tests.attempts(test.id).flatMap { Collector.test(concepts, test, it) }
        }
}
