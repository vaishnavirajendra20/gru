package com.gru.app.core.backup

import com.gru.app.core.storage.PendingRestore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import kotlin.random.Random

class BackupArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    private val big = Random(1).nextBytes(200_000)

    private fun backup(passphrase: String?): ByteArray {
        val source = folder.newFile().apply { writeBytes(big) }
        val out = ByteArrayOutputStream()
        BackupWriter(out, passphrase).use {
            it.file("documents/a/original.pdf", source)
            it.settings("display", SettingsCodec.write(mapOf("contrast" to true, "break" to 25)))
            it.finish(7, 20, listOf("documents", "notebooks"))
        }
        return out.toByteArray()
    }

    private fun restore(
        bytes: ByteArray,
        passphrase: String?,
        root: File = folder.newFolder(),
    ): Pair<BackupRecord, PendingRestore> {
        val pending = PendingRestore(root)
        return stage(ByteArrayInputStream(bytes), passphrase, pending, 20) to pending
    }

    private fun refused(
        bytes: ByteArray,
        passphrase: String?,
    ): Boolean =
        try {
            restore(bytes, passphrase)
            false
        } catch (ignored: IOException) {
            true
        } catch (ignored: GeneralSecurityException) {
            true
        }

    @Test
    fun `what goes in comes out, with and without a passphrase`() {
        listOf(null, "correct horse").forEach { passphrase ->
            val (record, pending) = restore(backup(passphrase), passphrase)
            assertEquals(2, record.files)
            assertEquals(listOf("documents", "notebooks"), record.areas)
            assertArrayEquals(big, pending.file("documents/a/original.pdf").readBytes())
        }
    }

    @Test
    fun `a sealed backup does not show what is in it`() {
        val sealed = String(backup("correct horse"), Charsets.ISO_8859_1)
        assertFalse("original.pdf" in sealed)
        assertTrue("original.pdf" in String(backup(null), Charsets.ISO_8859_1))
    }

    @Test
    fun `a wrong passphrase, a changed byte and a cut file are refused`() {
        val sealed = backup("correct horse")
        assertTrue(refused(sealed, "wrong"))
        assertTrue(refused(sealed, null))
        for (bytes in listOf(sealed, backup(null))) {
            val changed = bytes.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
            assertTrue(refused(changed, "correct horse"))
            assertTrue(refused(bytes.copyOf(bytes.size / 2), "correct horse"))
        }
        assertTrue(refused("hello".toByteArray(), null))
        // Losing even the list of files at the end is enough to refuse it.
        val plain = backup(null)
        val list = String(plain, Charsets.ISO_8859_1).indexOf("manifest")
        assertTrue(refused(plain.copyOf(list + 20), null))
        assertTrue(refused(sealed.copyOf(sealed.size - 1), "correct horse"))
    }

    @Test
    fun `a committed restore replaces the folders, and an uncommitted one changes nothing`() {
        val root = folder.newFolder()
        File(root, "documents/old").apply { mkdirs() }.resolve("x").writeText("old")
        File(root, "notebooks").apply { mkdirs() }.resolve("note").writeText("old")
        File(root, "models").apply { mkdirs() }.resolve("m").writeText("model")

        restore(backup(null), null, root)
        assertFalse(PendingRestore(root).takeOver { _, _ -> })
        assertEquals("old", File(root, "documents/old/x").readText())

        val (record, pending) = restore(backup(null), null, root)
        record.areas.forEach { pending.file(it).mkdirs() }
        pending.commit(record.areas)
        val extras = mutableListOf<String>()
        assertTrue(PendingRestore(root).takeOver { name, _ -> extras += name })
        assertEquals(listOf("display"), extras)
        assertArrayEquals(big, File(root, "documents/a/original.pdf").readBytes())
        assertFalse(File(root, "documents/old").exists())
        assertFalse(File(root, "notebooks/note").exists())
        assertEquals("model", File(root, "models/m").readText())
        assertFalse(PendingRestore(root).takeOver { _, _ -> })
    }

    @Test
    fun `a restore cut off part way is finished at the next start`() {
        val root = folder.newFolder()
        val (record, pending) = restore(backup(null), null, root)
        record.areas.forEach { pending.file(it).mkdirs() }
        pending.commit(record.areas)
        // As if the app died after moving the first folder.
        File(root, "restore-staging/files/documents").renameTo(File(root, "documents"))

        assertTrue(PendingRestore(root).takeOver { _, _ -> })
        assertArrayEquals(big, File(root, "documents/a/original.pdf").readBytes())
        assertTrue(File(root, "notebooks").isDirectory)
    }

    @Test
    fun `settings keep their types`() {
        val values = mapOf("a" to "two words\nand lines", "b" to false, "c" to 3, "d" to 4L, "e" to 1.5f)
        assertEquals(values, SettingsCodec.read(SettingsCodec.write(values)))
    }
}
