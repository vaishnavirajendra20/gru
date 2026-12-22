package com.gru.app.core.storage

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

class FileStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun store(free: Long = Long.MAX_VALUE) =
        FileStore(folder.root, reserveBytes = 10, freeSpace = { free }).also { it.ensureLayout() }

    @Test
    fun createsEveryArea() {
        store()
        StorageArea.entries.forEach { assertTrue(File(folder.root, it.folder).isDirectory) }
    }

    @Test
    fun writeReturnsSizeAndChecksum() {
        val store = store()
        val result = store.write(StorageArea.DOCUMENTS, "d1/original.txt", "abc".byteInputStream())
        val stored = (result as AppResult.Ok).value
        assertEquals(3L, stored.bytes)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", stored.sha256)
        assertEquals(stored.sha256, store.sha256(stored.file))
        assertEquals(3L, store.usedBytes(StorageArea.DOCUMENTS))
    }

    @Test
    fun failedWriteKeepsTheOldContentAndLeavesNoTempFile() {
        val store = store()
        store.write(StorageArea.MEMORY, "note", "old".byteInputStream())
        val result = store.write(StorageArea.MEMORY, "note", BreaksAfterOneByte())
        assertEquals(AppResult.Err(AppError.FileUnreadable), result)
        assertEquals("old", store.resolve(StorageArea.MEMORY, "note").readText())
        assertEquals(listOf("note"), File(folder.root, "memory").list()?.toList())
    }

    @Test
    fun rejectedContentNeverReplacesTheTarget() {
        val store = store()
        store.write(StorageArea.MODELS, "m", "good".byteInputStream())
        val check = WriteCheck(reject = { _, _ -> AppError.ModelCorrupt })
        val result = store.write(StorageArea.MODELS, "m", "bad".byteInputStream(), check = check)
        assertEquals(AppResult.Err(AppError.ModelCorrupt), result)
        assertEquals("good", store.resolve(StorageArea.MODELS, "m").readText())
        assertEquals(listOf("m"), File(folder.root, "models").list()?.toList())
    }

    @Test
    fun startUpRemovesTempFilesOfAKilledProcess() {
        val store = store()
        val left = store.resolve(StorageArea.MODELS, "model.bin.tmp-123").apply { writeText("half") }
        store.ensureLayout()
        assertFalse(left.exists())
    }

    @Test
    fun refusesWhenTheReserveWouldBeUsed() {
        val result = store(free = 12).write(StorageArea.EXPORTS, "x", "abc".byteInputStream(), expectedBytes = 3)
        assertEquals(AppResult.Err(AppError.StorageFull), result)
    }

    @Test
    fun pathsCannotLeaveTheirArea() {
        val store = store()
        listOf("../models/x", "..", "").forEach {
            assertThrows(IllegalArgumentException::class.java) { store.resolve(StorageArea.DOCUMENTS, it) }
        }
    }

    private class BreaksAfterOneByte : InputStream() {
        private var reads = 0

        override fun read(): Int = if (reads++ == 0) 'n'.code else throw IOException("simulated crash")
    }
}
