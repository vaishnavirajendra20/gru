package com.gru.app.core.storage

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Typed text that is not in the database yet, one small file each (plan T4.6.3). [put] returns once the file is in the
 * system's hands, so killing the app cannot lose it. A power cut can lose what was typed since the last database save.
 */
class NoteJournal(
    private val folder: File,
) {
    @Synchronized
    fun put(
        key: String,
        text: String,
    ) {
        folder.mkdirs()
        val temp = File(folder, "$key$PART")
        // On disk before the move, or a power cut could leave the new name with nothing in it.
        FileOutputStream(temp).use {
            it.write(text.toByteArray())
            it.fd.sync()
        }
        // Moving puts the whole new text in place at once, never half of it.
        Files.move(temp.toPath(), File(folder, key).toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    @Synchronized
    fun all(): Map<String, String> =
        folder
            .listFiles()
            .orEmpty()
            .filter { !it.name.endsWith(PART) }
            .associate { it.name to it.readText() }

    /** Forgets [key], unless more has been typed since [saved] was read. */
    @Synchronized
    fun clear(
        key: String,
        saved: String,
    ) {
        val file = File(folder, key)
        if (file.isFile && file.readText() == saved) file.delete()
    }

    private companion object {
        const val PART = ".part"
    }
}
