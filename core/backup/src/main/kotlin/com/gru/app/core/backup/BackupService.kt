package com.gru.app.core.backup

import android.content.Context
import android.database.SQLException
import androidx.core.content.edit
import com.gru.app.core.database.DatabaseCopy
import com.gru.app.core.storage.PendingRestore
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException

/** Folders that a backup leaves out: models are large and can be had again; exports are copies already. */
private val LEFT_OUT = setOf("models", "exports", "restore-staging", "profileInstalled")

/** The folders a backup always speaks for, so that restoring one without notes also clears notes. */
private val ALWAYS = listOf("database", "documents", "diagrams", "memory", "sessions", "notebooks")

/** The settings files that travel with a backup. */
val BACKED_UP_SETTINGS = listOf("display", "teaching", "revision")

/** Backup and restore of everything the student has made or set (plan Part 10.1). Calls block. */
class BackupService(
    private val context: Context,
    private val files: File = context.filesDir,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val pending = PendingRestore(files)

    fun export(
        out: OutputStream,
        passphrase: String?,
    ): BackupRecord {
        val copy = File(context.cacheDir, "backup-database")
        try {
            BackupWriter(out, passphrase).use { writer ->
                val database = File(files, DatabaseCopy.PATH)
                if (database.isFile) {
                    try {
                        DatabaseCopy.snapshot(database, copy)
                    } catch (e: SQLException) {
                        throw IOException("the database could not be copied", e)
                    }
                    writer.file(DatabaseCopy.PATH, copy)
                }
                val areas = (ALWAYS + files.list().orEmpty()).distinct().filterNot { it in LEFT_OUT }
                areas.filter { it != "database" }.forEach { area -> addAll(writer, File(files, area)) }
                BACKED_UP_SETTINGS.forEach { name ->
                    writer.settings(name, SettingsCodec.write(preferences(name).all))
                }
                return writer.finish(now(), DatabaseCopy.SCHEMA, areas)
            }
        } finally {
            copy.delete()
        }
    }

    /**
     * Checks the backup in [input] and, if every file in it is sound, has it take over at the next start. Until this
     * returns normally, nothing of the student's has changed.
     */
    fun prepare(
        input: InputStream,
        passphrase: String?,
    ): BackupRecord =
        try {
            pending.discard()
            val record = stage(input, passphrase, pending, DatabaseCopy.SCHEMA)
            val database = pending.file(DatabaseCopy.PATH)
            if (database.isFile && !DatabaseCopy.sound(database)) {
                throw BackupProblem(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE)
            }
            record.areas.forEach { pending.file(it).mkdirs() }
            pending.commit(record.areas.filterNot { it in LEFT_OUT })
            record
        } catch (problem: BackupProblem) {
            pending.discard()
            throw problem
        } catch (e: IOException) {
            pending.discard()
            throw damaged(e)
        } catch (e: GeneralSecurityException) {
            pending.discard()
            throw damaged(e)
        } catch (e: IllegalArgumentException) {
            // A path that tries to leave the restore folder.
            pending.discard()
            throw damaged(e)
        }

    /** Drops a prepared restore that the student did not go through with. */
    fun cancel() = pending.discard()

    /** Puts a prepared restore in place. Call at start-up before anything opens the database or the files. */
    fun applyPending(): Boolean =
        pending.takeOver { name, bytes ->
            if (name in BACKED_UP_SETTINGS) {
                preferences(name).edit(commit = true) {
                    clear()
                    SettingsCodec.read(String(bytes)).forEach { (key, value) ->
                        when (value) {
                            is String -> putString(key, value)
                            is Boolean -> putBoolean(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                        }
                    }
                }
            }
        }

    private fun damaged(cause: Exception) = BackupProblem(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE).apply { initCause(cause) }

    private fun preferences(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun addAll(
        writer: BackupWriter,
        folder: File,
    ) {
        folder
            .walkTopDown()
            .filter { it.isFile && ".tmp-" !in it.name && !it.name.endsWith(".part") }
            .sortedBy { it.path }
            .forEach { writer.file(it.relativeTo(files).invariantSeparatorsPath, it) }
    }
}
