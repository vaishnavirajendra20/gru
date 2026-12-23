package com.gru.app.core.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.PageBlock
import com.gru.app.core.model.SearchFilter
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Part 3.6: filtering, damage and deletion of the search indexes. */
class SearchIndexTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "index-test.db")

    private lateinit var database: GruDatabase
    private lateinit var documents: DocumentStore
    private lateinit var vectors: VectorStore
    private lateinit var index: IndexStore

    @Before
    fun open() {
        listOf("", "-wal", "-shm", ".lck", "-journal").forEach { File(file.path + it).delete() }
        connect()
    }

    @After
    fun close() = database.close()

    private fun connect() {
        database = GruDatabase.open(context, file)
        documents = RoomDocumentStore(database.documents(), database.chunks(), database.indexes())
        vectors = RoomVectorStore(database.embeddings())
        index = RoomIndexStore(database.indexes())
    }

    /** Changes the file behind the app's back, as damage would. */
    private fun damage(vararg statements: String) {
        database.close()
        BundledSQLiteDriver().open(file.path).also { connection ->
            statements.forEach(connection::execSQL)
            connection.close()
        }
        connect()
    }

    /** Counted with the app's connection closed, which would otherwise hold the file locked. */
    private fun rows(table: String): Long {
        database.close()
        val connection = BundledSQLiteDriver().open(file.path)
        val statement = connection.prepare("SELECT COUNT(*) FROM $table")
        statement.step()
        return statement.getLong(0).also {
            statement.close()
            connection.close()
            connect()
        }
    }

    private suspend fun add(
        id: String,
        vararg chunks: DocumentChunk,
    ) {
        documents.insert(Document(id, id, "hash-$id", 1, 1, DocumentState.READY))
        documents.replaceChunks(id, chunks.toList())
        vectors.pending("m", 100).forEach { vectors.save(it.id, "m", byteArrayOf(1, 2)) }
    }

    private fun chunk(
        document: String,
        position: Int,
        page: Int,
        path: String,
        type: ElementType = ElementType.PARAGRAPH,
    ) = DocumentChunk(document, page, position, null, "cell number $position", sectionPath = path, type = type)

    private suspend fun found(filter: SearchFilter): Set<String> {
        val words = documents.search("cell", filter, 20).map { "${it.chunk.documentId}${it.chunk.position}" }.toSet()
        val stored = vectors.vectors("m", filter).map { it.chunkId }
        val byVector = vectors.chunks(stored).map { "${it.chunk.documentId}${it.chunk.position}" }.toSet()
        assertEquals("both searches see the same chunks", words, byVector)
        return words
    }

    @Test
    fun filtersLimitBothSearches() =
        runBlocking {
            add(
                "a",
                chunk("a", 0, 1, "Cells"),
                chunk("a", 1, 2, "Cells > Walls", ElementType.TABLE),
                chunk("a", 2, 3, "Cellsize"),
            )
            add("b", chunk("b", 0, 1, "Cells"))
            assertEquals(setOf("a0", "a1", "a2", "b0"), found(SearchFilter()))
            assertEquals(setOf("b0"), found(SearchFilter(documents = setOf("b"))))
            assertEquals(emptySet<String>(), found(SearchFilter(documents = emptySet())))
            assertEquals(setOf("a0", "a1", "b0"), found(SearchFilter(chapter = "Cells")))
            assertEquals(setOf("a1", "a2"), found(SearchFilter(pages = 2..3)))
            assertEquals(setOf("a1"), found(SearchFilter(types = setOf(ElementType.TABLE))))
            // Pages of vectors follow one another by chunk id.
            val first = vectors.vectors("m", limit = 3)
            val rest = vectors.vectors("m", after = first.last().chunkId, limit = 3)
            assertEquals(3 to 1, first.size to rest.size)
        }

    @Test
    fun chunksOfAVersionStillBeingImportedAreNotSearched() =
        runBlocking {
            add("a", chunk("a", 0, 1, "").copy(version = 2))
            assertEquals(emptySet<String>(), found(SearchFilter()))
            documents.update(Document("a", "a", "hash-a", 1, 1, DocumentState.READY, version = 2))
            assertEquals(setOf("a0"), found(SearchFilter()))
        }

    @Test
    fun aWordIndexThatLostItsEntriesIsFoundOutAndRebuilt() =
        runBlocking {
            add("a", chunk("a", 0, 1, ""))
            assertTrue(index.wordsIntact())
            damage("INSERT INTO chunk_index(chunk_index) VALUES('delete-all')")
            assertFalse(index.wordsIntact())
            assertEquals(0, documents.search("cell", SearchFilter(), 5).size)
            index.rebuildWords()
            assertTrue(index.wordsIntact())
            assertEquals(1, documents.search("cell", SearchFilter(), 5).size)
        }

    @Test
    fun aSearchThatHitsDamageRebuildsAndAnswers() =
        runBlocking {
            add("a", chunk("a", 0, 1, ""))
            damage("UPDATE chunk_index_data SET block = x'ffffffff' WHERE id > 10")
            assertEquals(1, documents.search("cell", SearchFilter(), 5).size)
            assertTrue(index.wordsIntact())
        }

    @Test
    fun damagedVectorsAreDroppedSoThatTheyAreMadeAgain() =
        runBlocking {
            add("a", chunk("a", 0, 1, ""), chunk("a", 1, 1, ""), chunk("a", 2, 1, ""))
            assertEquals(0, index.removeDamagedVectors())
            damage("UPDATE chunk_embedding SET vector = x'0900' WHERE chunkId = (SELECT MIN(id) FROM document_chunk)")
            assertEquals(1, index.removeDamagedVectors())
            assertEquals(1, vectors.pendingCount("m"))
            index.removeAllVectors()
            assertEquals(3, vectors.pendingCount("m"))
        }

    @Test
    fun deletingADocumentLeavesNothingOfIt() =
        runBlocking {
            add("a", chunk("a", 0, 1, ""))
            val block = PageBlock(BlockType.TABLE, "x", 0f, 0f, 1f, 1f)
            documents.addPage(DocumentPage("a", 1, "cell"), 1, listOf(block))
            RoomImportStore(database.imports()).saveJob(ImportJob("a", 2, "a.pdf", listOf("content://a")))
            documents.delete("a")
            val tables = listOf("document", "document_page", "page_block", "document_chunk", "chunk_embedding", "index_job")
            assertEquals(tables.associateWith { 0L }, tables.associateWith(::rows))
            // Fails if the word index still had entries for rows that are gone.
            assertTrue(index.wordsIntact())
        }
}
