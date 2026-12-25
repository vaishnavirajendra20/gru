package com.gru.app.core.handwriting

import com.gru.app.core.aiapi.Box
import com.gru.app.core.aiapi.HandwritingRecognitionProvider
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.RecognitionCandidate
import com.gru.app.core.aiapi.Stroke
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.InkFile
import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import com.gru.app.core.model.Interpretation
import com.gru.app.core.model.ReadingKind
import com.gru.app.core.model.StudyAction
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

/** Says how many strokes it was given, and is unsure of the first letter. */
private class Counting : HandwritingRecognitionProvider {
    var fail = false

    override suspend fun recognize(
        strokes: List<Stroke>,
        region: Box?,
        language: String,
    ): AppResult<List<RecognitionCandidate>> =
        if (fail) {
            AppResult.Err(AppError.ModelMissing)
        } else {
            AppResult.Ok(listOf(RecognitionCandidate(UntrustedText("${strokes.size} strokes"), 0.5f, listOf(0..0))))
        }
}

private object NoMaths : MathRecognitionProvider {
    override suspend fun recognize(input: MathInput): AppResult<List<RecognitionCandidate>> = AppResult.Ok(emptyList())
}

class ReadingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun stroke(
        x: Float,
        y: Float,
        at: Long,
    ) = InkStroke(InkTool.PEN, -1, 3f, listOf(InkPoint(x, y), InkPoint(x + 10, y + 40)), at)

    private val sheet = InkSheet(listOf(stroke(20f, 100f, 1), stroke(40f, 100f, 2), stroke(20f, 300f, 3)))
    private var ids = 0
    private val words = Counting()
    private val transcriber = Transcriber(words, NoMaths, { "r${++ids}" }, { 7 })

    private fun bytes() = ByteArrayOutputStream().also { InkFile.write(sheet, it) }.toByteArray()

    @Test
    fun linesAreReadInOrderAndWhatCannotBeReadStaysEmpty() =
        runTest {
            val reading = (transcriber.read(sheet, ReadingKind.TEXT) as AppResult.Ok).value
            assertEquals("2 strokes\n1 strokes", reading.text)
            assertEquals(listOf(listOf(1L, 2L), listOf(3L)), reading.lines.map { it.strokes })
            assertEquals(listOf(0..0), reading.lines[0].doubtful)
            val maths = (transcriber.read(sheet, ReadingKind.MATHS, setOf(0)) as AppResult.Ok).value
            assertEquals(listOf(""), maths.lines.map { it.read })
            words.fail = true
            assertEquals(AppResult.Err(AppError.ModelMissing), transcriber.read(sheet, ReadingKind.TEXT))
        }

    @Test
    fun nothingDoneWithAReadingChangesTheStrokesOrAnEarlierVersion() =
        runTest {
            val files = FileStore(folder.newFolder()).apply { ensureLayout() }
            val written = bytes()
            files.write(StorageArea.NOTEBOOKS, "n/ink", written.inputStream(), written.size.toLong())
            val records = HandwritingRecords(files)
            val key = HandwritingRecords.Key("n", "b")
            val reading = (transcriber.read(sheet, ReadingKind.TEXT) as AppResult.Ok).value
            records.add(key, reading)
            val corrected = reading.copy(lines = reading.lines.map { it.copy(corrected = "mine") }, confirmed = true)
            records.add(key, corrected)
            records.add(key, Interpretation("i1", reading.id, StudyAction.EXPLAIN, "because", 8))

            val kept = records.of(key)
            assertEquals(listOf(reading, corrected), kept.readings)
            assertEquals("because", kept.interpretations.single().text)
            records.remove(key, reading.id)
            assertTrue(records.of(key).readings.isEmpty() && records.of(key).interpretations.isEmpty())
            assertArrayEquals(written, files.resolve(StorageArea.NOTEBOOKS, "n/ink").readBytes())
            assertArrayEquals(written, bytes())
        }
}
