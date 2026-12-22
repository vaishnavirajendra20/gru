package com.gru.app.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.Conversation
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
        // Validates the result against the exported version 2 schema.
        helper.runMigrationsAndValidate(2, listOf(MIGRATION_1_2)).close()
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
