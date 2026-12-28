package com.gru.app.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.StudyDay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class StudyTimeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.filesDir, "study-time-test.db")

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), GruDatabase::class)

    @Before
    @After
    fun removeFile() {
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    @Test
    fun migratesFromVersion21() {
        helper.createDatabase(21).close()
        helper.runMigrationsAndValidate(22, listOf(MIGRATION_21_22)).close()
    }

    @Test
    fun timeAddsUpByDayAndTheGoalCanBeGivenBack() =
        runBlocking {
            val database = GruDatabase.open(instrumentation.targetContext, file)
            val store = RoomStudyTimeStore(database.studyTime())
            store.add(10, 60)
            store.add(10, 30)
            store.add(9, 5)
            assertEquals(listOf(StudyDay(9, 5), StudyDay(10, 90)), store.days().first())
            assertNull(store.goal().first())
            store.setGoal(25)
            assertEquals(25, store.goal().first())
            store.setGoal(null)
            assertNull(store.goal().first())
            database.close()
        }
}
