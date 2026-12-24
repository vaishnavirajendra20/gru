package com.gru.app.core.database

import android.util.Log
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.Bookmark
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.Footprint
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.LibraryQuery
import com.gru.app.core.model.LibrarySort
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.PageSource
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.SearchFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

private const val MANY = 1_500
private const val PAGE = 50
private const val SLOWEST_MS = 1_000L

class LibraryStoreTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.filesDir, "library-test.db")

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), GruDatabase::class)

    private lateinit var database: GruDatabase
    private lateinit var documents: DocumentStore
    private lateinit var library: LibraryStore

    @Before
    fun open() {
        file.delete()
    }

    private fun start() {
        database = GruDatabase.open(instrumentation.targetContext, file)
        documents = RoomDocumentStore(database.documents(), database.chunks())
        library = RoomLibraryStore(database.library(), database.filing())
    }

    @After
    fun close() {
        if (::database.isInitialized) database.close()
    }

    private suspend fun add(
        id: String,
        title: String = id,
        pages: Int = 1,
        at: Long = 1,
    ) = documents.insert(Document(id, title, "hash-$id", 10, at, DocumentState.READY, pageCount = pages))

    @Test
    fun migratesFromVersion11() {
        helper.createDatabase(11).close()
        helper.runMigrationsAndValidate(12, listOf(MIGRATION_11_12)).close()
    }

    @Test
    fun migratesFromVersion12KeepingThePlace() {
        helper.createDatabase(12).apply {
            execSQL(
                "INSERT INTO document (id, title, sha256, sizeBytes, createdAt, updatedAt, state, pageCount, textPages, type, " +
                    "version, doubtfulPages) VALUES ('d', 't', 'h', 7, 1, 1, 'READY', 1, 1, 'PDF', 1, 0)",
            )
            execSQL("INSERT INTO reading_progress (documentId, page, openedAt) VALUES ('d', 4, 9)")
            close()
        }
        helper.runMigrationsAndValidate(13, listOf(MIGRATION_12_13)).apply {
            prepare("SELECT page, scroll, seconds FROM reading_progress").use {
                assertTrue(it.step())
                assertEquals(4L to 0L, it.getLong(0) to it.getLong(2))
            }
            close()
        }
    }

    @Test
    fun savingAPlaceKeepsTheTimeReadAndBookmarksGoWithTheDocument() =
        runBlocking {
            start()
            add("d")
            val feed = RoomLibraryFeed(database.feed())
            feed.save(ReadingProgress("d", 1, 1))
            feed.addTime("d", 20)
            feed.addTime("d", 5)
            feed.save(ReadingProgress("d", 3, 2, 0.5f))
            assertEquals(ReadingProgress("d", 3, 2, 0.5f, 25), feed.progressOf("d"))
            listOf(5, 2, 2).forEach { feed.setBookmark(Bookmark("d", it, 1), true) }
            assertEquals(listOf(2, 5), feed.bookmarks("d").first().map { it.page })
            feed.setBookmark(Bookmark("d", 5, 1), false)
            assertEquals(listOf(2), feed.bookmarks("d").first().map { it.page })

            documents.delete("d")

            assertEquals(emptyList<Bookmark>(), feed.bookmarks("d").first())
        }

    @Test
    fun migratesFromVersion13() {
        helper.createDatabase(13).close()
        helper.runMigrationsAndValidate(14, listOf(MIGRATION_13_14)).close()
    }

    @Test
    fun annotationsAreKeptAsWrittenAndGoWithTheDocument() =
        runBlocking {
            start()
            add("d")
            val store = RoomAnnotationStore(database.annotations())
            val boxes = listOf(PageBox(0.1f, 0.2f, 0.33333f, 0.25f), PageBox(0.1f, 0.26f, 0.9f, 0.3f))
            val mark =
                PageAnnotation("a", "d", 1, 2, AnnotationType.HIGHLIGHT, HighlightColour.PINK, boxes, "cells divide", "when", ".", "", 5)
            store.save(mark)
            store.save(mark.copy(id = "b", page = 1, type = AnnotationType.NOTE, note = "ask; why, \"this\"?"))
            store.save(mark.copy(colour = HighlightColour.BLUE, updatedAt = 9))

            val saved = store.annotations("d").first()
            assertEquals(listOf("b", "a"), saved.map { it.id })
            assertEquals(mark.copy(colour = HighlightColour.BLUE, updatedAt = 9), saved.last())
            store.delete("b")
            assertEquals(listOf("a"), store.of("d").map { it.id })

            documents.delete("d")

            assertEquals(emptyList<PageAnnotation>(), store.of("d"))
        }

    @Test
    fun removingADocumentLeavesNothingOfItBehind() =
        runBlocking {
            start()
            add("d")
            documents.addPage(DocumentPage("d", 1, "Cells divide.", PageSource.EMBEDDED, null))
            documents.replaceChunks("d", listOf(DocumentChunk("d", 1, 0, null, "Cells divide.")))
            library.file(Filing("d", subject = "Biology", tags = setOf("exam")))
            RoomLibraryFeed(database.feed()).save(ReadingProgress("d", 1, 1))
            assertEquals(Footprint(1, 1, 0), library.footprint("d"))

            documents.delete("d")

            assertEquals(Footprint(0, 0, 0), library.footprint("d"))
            assertEquals(emptyMap<String, Filing>(), library.filings().first())
            assertEquals(null, database.feed().progressOf("d"))
            assertTrue(documents.search("cells", SearchFilter(), 5).isEmpty())
        }

    @Test
    fun movingAndRemovingFoldersKeepsEveryDocument() =
        runBlocking {
            start()
            listOf(Folder("a", "Science"), Folder("b", "Physics", "a"), Folder("c", "Forces", "b")).forEach { library.save(it) }
            add("d")
            library.file(Filing("d", folderId = "b"))

            library.save(Folder("b", "Physics", null))
            assertEquals(
                "b",
                library
                    .filings()
                    .first()
                    .getValue("d")
                    .folderId,
            )
            assertEquals(listOf("d"), library.page(LibraryQuery(folderId = "b"), PAGE).first().map { it.id })

            library.removeFolder("b")
            assertEquals(
                null,
                library
                    .filings()
                    .first()
                    .getValue("d")
                    .folderId,
            )
            assertEquals(
                null,
                library
                    .folders()
                    .first()
                    .single { it.id == "c" }
                    .parentId,
            )
            assertEquals(listOf("d"), library.page(LibraryQuery(), PAGE).first().map { it.id })
        }

    @Test
    fun filtersAndSortsApply() =
        runBlocking {
            start()
            add("1", "beta", pages = 3, at = 1)
            add("2", "Alpha", pages = 9, at = 2)
            add("3", "gamma", pages = 1, at = 3)
            library.file(Filing("1", subject = "Physics", tags = setOf("exam", " exam ")))
            library.file(Filing("3", archived = true))

            suspend fun ids(query: LibraryQuery) = library.page(query, PAGE).first().map { it.id }
            assertEquals(listOf("2", "1"), ids(LibraryQuery()))
            assertEquals(listOf("2", "1"), ids(LibraryQuery(sort = LibrarySort.NAME)))
            assertEquals(listOf("2", "1"), ids(LibraryQuery(sort = LibrarySort.LONGEST)))
            assertEquals(listOf("1"), ids(LibraryQuery(subject = "Physics", tag = "exam", title = "BET")))
            assertEquals(listOf("3"), ids(LibraryQuery(archived = true)))
            assertEquals(setOf("1", "2"), library.ids(LibraryQuery(anyFolder = true)))
        }

    @Test
    fun aLargeLibraryIsReadAPageAtATime() =
        runBlocking {
            start()
            repeat(MANY) { add("id$it", "Book ${MANY - it}", at = it.toLong()) }
            repeat(LibrarySort.entries.size) { at ->
                val sort = LibrarySort.entries[at]
                val begin = System.nanoTime()
                val first = library.page(LibraryQuery(sort = sort), PAGE).first()
                val took = (System.nanoTime() - begin) / 1_000_000
                Log.i("LIBRARY", "first page of $MANY by $sort: $took ms")
                assertEquals(PAGE, first.size)
                assertTrue("$sort took $took ms", took < SLOWEST_MS)
            }
            assertEquals(2 * PAGE, library.page(LibraryQuery(), 2 * PAGE).first().size)
        }
}
