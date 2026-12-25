package com.gru.app.core.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.MemoryCandidate
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.Provenance
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryStoreTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, GruDatabase::class.java)
            .setDriver(BundledSQLiteDriver())
            .build()
    private val store = RoomMemoryStore(database.memories())

    @After
    fun close() = database.close()

    private fun record(value: String) =
        MemoryRecord(
            about = MemoryCandidate(MemoryCategory.PREFERENCE, "depth", value, Provenance.EXPLICIT, 1f, "You said so"),
            createdAt = 1,
            confirmedAt = 1,
        )

    @Test
    fun aReplacedRecordIsNotCurrentAndForgettingRemovesItsHistoryToo() =
        runBlocking {
            store.add(record("simple"))
            store.replace(store.current().single(), record("detailed"))
            assertEquals(listOf("detailed"), store.current().map { it.about.value })
            store.forget(store.current().single())
            assertEquals(emptyList<MemoryRecord>(), store.current())
        }
}
