package com.gru.app.core.handwriting

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.DrawingReadings
import com.gru.app.core.model.DrawingReadingsJson
import com.gru.app.core.model.Interpretation
import com.gru.app.core.model.Reading
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea

/** Readings kept of each version; the oldest go first. */
private const val MOST_KEPT = 50

/**
 * The records of one drawing, kept in a file of their own beside the stroke files, which this class cannot write to.
 * [key] names the drawing: its notebook and block. Calls block, so run them on the IO dispatcher.
 */
class HandwritingRecords(
    private val files: FileStore,
) {
    /** Empty when nothing has been read, or when the file cannot be understood. */
    fun of(key: Key): DrawingReadings {
        val file = files.resolve(StorageArea.NOTEBOOKS, key.path)
        if (!file.isFile) return DrawingReadings()
        return try {
            DrawingReadingsJson.read(file.readText())
        } catch (ignored: IllegalArgumentException) {
            DrawingReadings()
        } catch (ignored: NoSuchElementException) {
            DrawingReadings()
        }
    }

    /** A new reading or a new version of one; earlier versions stay. False if it could not be written. */
    fun add(
        key: Key,
        reading: Reading,
    ): Boolean = of(key).let { write(key, it.copy(readings = (it.readings + reading).takeLast(MOST_KEPT))) }

    fun add(
        key: Key,
        interpretation: Interpretation,
    ): Boolean = of(key).let { write(key, it.copy(interpretations = (it.interpretations + interpretation).takeLast(MOST_KEPT))) }

    /** Takes away a reading with every version of it and what was made of it. The strokes are not touched. */
    fun remove(
        key: Key,
        readingId: String,
    ): Boolean {
        val all = of(key)
        return write(
            key,
            DrawingReadings(
                all.readings.filterNot { it.id == readingId },
                all.interpretations.filterNot { it.readingId == readingId },
            ),
        )
    }

    fun removeAll(key: Key) = files.delete(StorageArea.NOTEBOOKS, key.path)

    private fun write(
        key: Key,
        value: DrawingReadings,
    ): Boolean {
        val bytes = DrawingReadingsJson.write(value).toByteArray()
        return files.write(StorageArea.NOTEBOOKS, key.path, bytes.inputStream(), bytes.size.toLong()) is AppResult.Ok
    }

    data class Key(
        val notebookId: String,
        val blockId: String,
    ) {
        val path get() = "$notebookId/read-$blockId.json"
    }
}
