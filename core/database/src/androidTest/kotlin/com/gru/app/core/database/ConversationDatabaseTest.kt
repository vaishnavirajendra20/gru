package com.gru.app.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.EmbeddingSet
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ImportStage
import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.Role
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SessionSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ConversationDatabaseTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.cacheDir, "conversation-test.db")

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), GruDatabase::class)

    @Before
    fun removeOldFile() {
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    @Test
    fun migratesFromVersion1() {
        helper.createDatabase(1).apply {
            execSQL("INSERT INTO probe (id, label) VALUES (1, 'x')")
            close()
        }
        // Validates the result against the exported schema.
        helper.runMigrationsAndValidate(5, listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)).close()
    }

    @Test
    fun migratesFromVersion2KeepingConversations() {
        helper.createDatabase(2).apply {
            execSQL("INSERT INTO conversation (id, title, createdAt, updatedAt) VALUES ('c', 't', 1, 1)")
            close()
        }
        helper.runMigrationsAndValidate(3, listOf(MIGRATION_2_3)).apply {
            prepare("SELECT COUNT(*) FROM conversation").use {
                it.step()
                assertEquals(1L, it.getLong(0))
            }
            close()
        }
    }

    @Test
    fun migratesFromVersion3AndTheNewIndexWorks() {
        helper.createDatabase(3).close()
        helper.runMigrationsAndValidate(4, listOf(MIGRATION_3_4)).apply {
            execSQL(
                "INSERT INTO document (id, title, sha256, sizeBytes, createdAt, updatedAt, state, pageCount, textPages) " +
                    "VALUES ('d', 't', 'h', 1, 1, 1, 'READY', 1, 1)",
            )
            execSQL("INSERT INTO document_chunk (documentId, page, position, text) VALUES ('d', 1, 0, 'net force')")
            prepare("SELECT COUNT(*) FROM chunk_index WHERE chunk_index MATCH 'forces'").use {
                it.step()
                assertEquals(1L, it.getLong(0))
            }
            close()
        }
    }

    @Test
    fun removingADocumentRemovesItFromSearch() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val store = RoomDocumentStore(database.documents(), database.chunks())
            val document = Document("d", "Cells", "hash", 10, 1, DocumentState.READY)
            store.insert(document)
            store.replaceChunks("d", listOf(DocumentChunk("d", 1, 0, null, "A cell is a unit of life.")))
            assertEquals(1, store.search("cell", SearchFilter(), 5).size)
            store.delete("d")
            // A row left in the index would be joined to nothing, so look at the index itself.
            database.close()
            val connection = BundledSQLiteDriver().open(file.path)
            connection.prepare("SELECT COUNT(*) FROM chunk_index WHERE chunk_index MATCH 'cell'").use {
                it.step()
                assertEquals(0L, it.getLong(0))
            }
            connection.close()
        }

    @Test
    fun migratesFromVersion4() {
        helper.createDatabase(4).close()
        helper.runMigrationsAndValidate(5, listOf(MIGRATION_4_5)).close()
    }

    @Test
    fun migratesFromVersion5KeepingDocumentsAsVersionOne() {
        helper.createDatabase(5).apply {
            execSQL(
                "INSERT INTO document (id, title, sha256, sizeBytes, createdAt, updatedAt, state, pageCount, textPages) " +
                    "VALUES ('d', 't', 'h', 7, 1, 1, 'READY', 1, 1)",
            )
            execSQL("INSERT INTO document_page (documentId, number, text) VALUES ('d', 1, 'net force')")
            close()
        }
        helper.runMigrationsAndValidate(6, listOf(MIGRATION_5_6)).apply {
            prepare(
                "SELECT d.type, d.version, p.text, v.sha256 FROM document d JOIN document_page p ON p.documentId = d.id " +
                    "AND p.version = 1 JOIN document_version v ON v.documentId = d.id AND v.number = 1",
            ).use {
                assertEquals(true, it.step())
                assertEquals(listOf("PDF", "1", "net force", "h"), (0..3).map(it::getText))
            }
            close()
        }
    }

    @Test
    fun migratesFromVersion6TreatingPagesAsTheFilesOwnText() {
        helper.createDatabase(6).apply {
            execSQL(
                "INSERT INTO document (id, title, sha256, sizeBytes, createdAt, updatedAt, state, pageCount, textPages) " +
                    "VALUES ('d', 't', 'h', 7, 1, 1, 'READY', 1, 1)",
            )
            execSQL("INSERT INTO document_page (documentId, version, number, text) VALUES ('d', 1, 1, 'net force')")
            close()
        }
        helper.runMigrationsAndValidate(7, listOf(MIGRATION_6_7)).apply {
            prepare("SELECT d.doubtfulPages, p.source, p.confidence IS NULL FROM document d, document_page p").use {
                assertEquals(true, it.step())
                assertEquals(listOf("0", "EMBEDDED", "1"), (0..2).map(it::getText))
            }
            close()
        }
    }

    @Test
    fun migratesFromVersion7KeepingChunksSearchable() {
        helper.createDatabase(7).apply {
            execSQL(
                "INSERT INTO document (id, title, sha256, sizeBytes, createdAt, updatedAt, state, pageCount, textPages) " +
                    "VALUES ('d', 't', 'h', 7, 1, 1, 'READY', 1, 1)",
            )
            execSQL("INSERT INTO document_chunk (documentId, page, position, text) VALUES ('d', 1, 0, 'net force')")
            close()
        }
        helper.runMigrationsAndValidate(8, listOf(MIGRATION_7_8)).apply {
            prepare("SELECT blockType, chunkId, previousId IS NULL, text FROM document_chunk").use {
                assertEquals(true, it.step())
                assertEquals(listOf("PARAGRAPH", "", "1", "net force"), (0..3).map(it::getText))
            }
            close()
        }
    }

    @Test
    fun migratesFromVersion8AndRecordsWhatMadeEachSetOfVectors() =
        runBlocking {
            helper.createDatabase(8).close()
            helper.runMigrationsAndValidate(9, listOf(MIGRATION_8_9)).close()
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            val vectors = RoomVectorStore(database.embeddings())
            documents.insert(Document("d", "Cells", "hash", 10, 1, DocumentState.READY))
            documents.replaceChunks("d", listOf(DocumentChunk("d", 1, 0, null, "A cell.")))
            val chunk = vectors.pending("m@1", 5).single()
            val old = EmbeddingSet("m@1", "m", "1", 2, "l2,int8", 10)
            val new = EmbeddingSet("m@2", "m", "2", 2, "l2,int8", 20)
            vectors.record(old)
            vectors.record(old.copy(createdAt = 99))
            vectors.save(chunk.id, old.key, byteArrayOf(1, 2))
            vectors.record(new)
            assertEquals(listOf(old, new), vectors.sets())
            vectors.save(chunk.id, new.key, byteArrayOf(3, 4))
            vectors.keepOnly(new.key)
            assertEquals(listOf(new), vectors.sets())
            assertEquals(0, vectors.vectors(old.key).size)
            assertEquals(1, vectors.vectors(new.key).size)
            database.close()
        }

    @Test
    fun migratesFromVersion18AndKeepsTheLatexOfAFormula() =
        runBlocking {
            helper.createDatabase(18).close()
            helper.runMigrationsAndValidate(19, listOf(MIGRATION_18_19)).close()
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            documents.insert(Document("d", "Motion", "hash", 10, 1, DocumentState.READY))
            val formula = PageBlock(BlockType.FORMULA, "v² = u²", 0f, 0f, 1f, 1f, """v^2 = u^2""")
            documents.addPage(DocumentPage("d", 1, "v² = u²"), 1, listOf(formula))
            assertEquals(listOf(formula), documents.blocks("d", 1))
            database.close()
        }

    @Test
    fun migratesFromVersion19AndAddsTheTestbook() =
        runBlocking {
            helper.createDatabase(19).close()
            helper.runMigrationsAndValidate(20, listOf(MIGRATION_19_20)).close()
        }

    @Test
    fun migratesFromVersion20AndAddsWhatStage10Learns() =
        runBlocking {
            helper.createDatabase(20).close()
            helper.runMigrationsAndValidate(21, listOf(MIGRATION_20_21)).close()
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val learning = RoomLearningStore(database.learning())
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            documents.insert(Document("d", "Motion", "hash", 10, 1, DocumentState.READY))
            learning.addEvidence(listOf(Evidence("force", EvidenceSource.READ, "d:1", 1, "d")))
            learning.addEvidence(listOf(Evidence("force", EvidenceSource.TEST, "a:1", 2, share = 1f)))
            documents.delete("d")
            // What a file taught goes with it; a test's marking stays.
            assertEquals(listOf(EvidenceSource.TEST), learning.evidence().map { it.source })
            database.close()
        }

    @Test
    fun chunkDetailsAreStoredAndTheTextAroundAChunkIsFound() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            val context = RoomChunkContext(database.chunks())
            documents.insert(Document("d", "Cells", "hash", 10, 1, DocumentState.READY))
            val chunks =
                listOf("Walls are stiff.", "Water moves.", "Cells divide.").mapIndexed { i, text ->
                    DocumentChunk(
                        "d",
                        1,
                        i,
                        "Cells",
                        text,
                        id = "c$i",
                        sectionId = i / 2,
                        sectionPath = "Biology > Cells",
                        type = ElementType.DEFINITION,
                        confidence = 0.5f,
                        previousId = "p",
                        nextId = "n",
                        contentHash = "h$i",
                        parserVersion = "3",
                        chunkerVersion = "3",
                    )
                }
            documents.replaceChunks("d", chunks)
            assertEquals(chunks, context.neighbours("d", 1))
            assertEquals(chunks.take(2), context.section("d", 0))
            assertEquals(chunks[1], documents.search("water", SearchFilter(), 5).single().chunk)
            // The same text keeps its row and takes the new details.
            val moved = chunks[1].copy(position = 0, sectionPath = "Cells", nextId = null)
            documents.replaceChunks("d", listOf(moved))
            assertEquals(listOf(moved), context.neighbours("d", 0))
            database.close()
        }

    @Test
    fun unchangedChunksKeepTheirVectorsAndJobsSurvive() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            val imports = RoomImportStore(database.imports())
            val vectors = RoomVectorStore(database.embeddings())
            documents.insert(Document("d", "Cells", "hash", 10, 1, DocumentState.READY))
            documents.replaceChunks(
                "d",
                listOf(DocumentChunk("d", 1, 0, null, "Kept."), DocumentChunk("d", 2, 1, null, "Old.")),
            )
            vectors.pending("m", 5).forEach { vectors.save(it.id, "m", byteArrayOf(1)) }
            documents.replaceChunks(
                "d",
                listOf(DocumentChunk("d", 1, 0, null, "New."), DocumentChunk("d", 1, 1, null, "Kept.")),
            )
            assertEquals(1, vectors.pendingCount("m"))
            assertEquals(1, vectors.vectors("m").size)
            assertEquals(1, documents.search("kept", SearchFilter(), 5).size)
            assertEquals(0, documents.search("old", SearchFilter(), 5).size)

            val job = ImportJob("d", 2, "a.pdf", listOf("content://a", "content://b"), ImportStage.PARSE, page = 3)
            imports.saveJob(job)
            assertEquals(listOf(job), imports.jobs())
            documents.delete("d")
            assertEquals(emptyList<ImportJob>(), imports.jobs())
            database.close()
        }

    @Test
    fun vectorsGoWithTheirChunks() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            val vectors = RoomVectorStore(database.embeddings())
            documents.insert(Document("d", "Cells", "hash", 10, 1, DocumentState.READY))
            documents.replaceChunks("d", listOf(DocumentChunk("d", 1, 0, null, "A cell.")))
            val chunk = vectors.pending("m", 5).single()
            vectors.save(chunk.id, "m", byteArrayOf(1))
            assertEquals(0, vectors.pendingCount("m"))
            assertEquals("Cells", vectors.chunks(listOf(chunk.id)).single().documentTitle)
            documents.delete("d")
            assertEquals(0, vectors.vectors("m").size)
            // A vector that arrives after its chunk has gone is dropped, not an error.
            vectors.save(chunk.id, "m", byteArrayOf(1))
            assertEquals(0, vectors.vectors("m").size)
            database.close()
        }

    @Test
    fun migratesFromVersion10AndTheLibraryFeedFollowsChanges() =
        runBlocking {
            helper.createDatabase(10).close()
            helper.runMigrationsAndValidate(11, listOf(MIGRATION_10_11)).close()
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val documents = RoomDocumentStore(database.documents(), database.chunks())
            val feed = RoomLibraryFeed(database.feed())
            assertEquals(emptyList<Document>(), feed.documents().first())
            documents.insert(Document("d", "Cells", "hash", 10, 1, DocumentState.READY))
            feed.save(ReadingProgress("d", 3, 5))
            feed.save(ReadingProgress("d", 4, 6))
            assertEquals(
                "Cells",
                feed
                    .documents()
                    .first()
                    .single()
                    .title,
            )
            assertEquals(listOf(ReadingProgress("d", 4, 6)), feed.progress().first())
            documents.delete("d")
            assertEquals(null, feed.progressOf("d"))
            database.close()
        }

    @Test
    fun removingADocumentRemovesItsPages() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val store = RoomDocumentStore(database.documents(), database.chunks())
            store.insert(Document("d", "Cells", "hash", 10, 1))
            store.addPage(DocumentPage("d", 1, "text"))
            store.delete("d")
            assertEquals(0, store.pages("d").size)
            database.close()
        }

    @Test
    fun keepsAConversationAcrossReopeningAndDeletesAllOfIt() =
        runBlocking {
            var database = GruDatabase.open(instrumentation.targetContext, file)
            var store = RoomConversationStore(database.conversations())
            store.create(Conversation("c", "Cells", 1))
            store.append("c", "m1", Role.USER, "What is a cell?", 2)
            store.append("c", "m2", Role.ASSISTANT, "A unit of life.", 3)
            store.saveSummary("c", "s1", SessionSummary("first", 1, byModel = true), 4)
            store.saveSummary("c", "s2", SessionSummary("second", 2, byModel = false), 5)
            database.close()

            database = GruDatabase.open(instrumentation.targetContext, file)
            store = RoomConversationStore(database.conversations())
            assertEquals(listOf(1, 2), store.messages("c").map { it.position })
            assertEquals("second", store.summary("c")?.text)
            assertEquals(3L, store.conversations().single().updatedAt)
            store.delete("c")
            assertEquals(0, store.messages("c").size)
            assertNull(store.summary("c"))
            database.close()
        }
}
