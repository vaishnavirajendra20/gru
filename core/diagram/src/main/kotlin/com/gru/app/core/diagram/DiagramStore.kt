package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.storage.NoteJournal
import java.io.File

private val SAFE_ID = Regex("[A-Za-z0-9_-]{1,64}")

/** Saved diagrams, one file each. A save replaces the whole file at once, so a stop part way loses only that save. */
class DiagramStore(
    folder: File,
) {
    // The same whole-file-or-nothing store that keeps typed text.
    private val files = NoteJournal(folder)

    /** Newest first. A file that cannot be read is left where it is and not listed. */
    fun list(): List<Diagram> =
        files
            .all()
            .values
            .mapNotNull(DiagramJson::read)
            .sortedByDescending { it.updatedAtEpochMs }

    fun load(id: String): Diagram? = files.all()[id]?.let(DiagramJson::read)

    fun save(diagram: Diagram) {
        require(SAFE_ID.matches(diagram.id)) { "bad diagram id" }
        files.put(diagram.id, DiagramJson.write(diagram))
    }

    fun delete(id: String) {
        files.all()[id]?.let { files.clear(id, it) }
    }
}
