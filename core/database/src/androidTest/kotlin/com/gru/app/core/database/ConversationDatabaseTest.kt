package com.gru.app.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.Role
import com.gru.app.core.model.SessionSummary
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
        helper.runMigrationsAndValidate(3, listOf(MIGRATION_1_2, MIGRATION_2_3)).close()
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
    fun removingADocumentRemovesItsPages() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val store = RoomDocumentStore(database.documents())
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
