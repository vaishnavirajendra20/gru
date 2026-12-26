package com.gru.app.core.backup

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.DatabaseCopy
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/** Export from one set of files and restore into another, with the real database engine (rule Q11). */
class BackupRoundTripTest {
    private val real = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(real.cacheDir, "backup-test").apply { deleteRecursively() }

    /** A device of its own: separate files and separate settings. */
    private fun device(name: String): Context =
        object : ContextWrapper(real) {
            override fun getFilesDir() = File(root, name).apply { mkdirs() }

            override fun getSharedPreferences(
                file: String,
                mode: Int,
            ) = real.getSharedPreferences("$name-$file", mode)
        }

    @After
    fun clean() {
        root.deleteRecursively()
    }

    private fun database(
        context: Context,
        sql: List<String>,
    ) {
        val file = File(context.filesDir, DatabaseCopy.PATH)
        file.parentFile?.mkdirs()
        val database =
            android.database.sqlite.SQLiteDatabase
                .openOrCreateDatabase(file, null)
        sql.forEach(database::execSQL)
        database.close()
    }

    private val rules =
        listOf(
            "PRAGMA user_version = ${DatabaseCopy.SCHEMA}",
            "CREATE TABLE a (id TEXT PRIMARY KEY)",
            "CREATE TABLE b (id TEXT REFERENCES a(id))",
        )

    @Test
    fun originalsDatabaseAndSettingsComeBackAsTheyWere() {
        val old = device("old")
        val original = ByteArray(100_000) { (it % 251).toByte() }
        File(old.filesDir, "documents/d/original.pdf").apply { parentFile?.mkdirs() }.writeBytes(original)
        File(old.filesDir, "models/big.bin").apply { parentFile?.mkdirs() }.writeText("model")
        database(old, rules + "INSERT INTO a VALUES ('kept')")
        old
            .getSharedPreferences("display", 0)
            .edit()
            .putInt("break", 25)
            .commit()
        val out = ByteArrayOutputStream()
        BackupService(old).export(out, "pass phrase")

        val new = device("new")
        File(new.filesDir, "notebooks/stale").apply { parentFile?.mkdirs() }.writeText("stale")
        val service = BackupService(new)
        service.prepare(ByteArrayInputStream(out.toByteArray()), "pass phrase")
        assertTrue("nothing changes before the restart", File(new.filesDir, "notebooks/stale").exists())
        assertTrue(service.applyPending())

        assertArrayEquals(original, File(new.filesDir, "documents/d/original.pdf").readBytes())
        assertFalse(File(new.filesDir, "notebooks/stale").exists())
        assertFalse(File(new.filesDir, "models/big.bin").exists())
        assertEquals(25, new.getSharedPreferences("display", 0).getInt("break", 0))
        assertTrue(DatabaseCopy.sound(File(new.filesDir, DatabaseCopy.PATH)))
    }

    @Test
    fun aDatabaseThatBreaksItsOwnRulesIsNotRestored() {
        val old = device("broken")
        database(old, rules + "INSERT INTO b VALUES ('nobody')")
        val out = ByteArrayOutputStream()
        BackupService(old).export(out, null)

        val service = BackupService(device("target"))
        assertThrows(BackupProblem::class.java) { service.prepare(ByteArrayInputStream(out.toByteArray()), null) }
        assertFalse(service.applyPending())
    }
}
