package com.gru.app.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class AnswerSourceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.filesDir, "answer-source-test.db")

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), GruDatabase::class)

    @Before
    @After
    fun removeFile() {
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    @Test
    fun keepsEarlierMessagesWhenMigratingFromVersion22() {
        helper.createDatabase(22).apply {
            execSQL("INSERT INTO conversation VALUES ('c', NULL, 'title', 1, 1)")
            execSQL("INSERT INTO conversation_message VALUES ('m', 'c', 'ASSISTANT', 'kept', NULL, 1, 1, 1)")
            close()
        }
        val migrated = helper.runMigrationsAndValidate(23, listOf(MIGRATION_22_23))
        migrated.prepare("SELECT text, source FROM conversation_message").use {
            check(it.step() && it.getText(0) == "kept" && it.isNull(1))
        }
        migrated.close()
    }
}
