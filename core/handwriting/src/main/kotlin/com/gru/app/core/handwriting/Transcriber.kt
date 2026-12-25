package com.gru.app.core.handwriting

import com.gru.app.core.aiapi.HandwritingRecognitionProvider
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.RecognitionCandidate
import com.gru.app.core.aiapi.Stroke
import com.gru.app.core.aiapi.StrokePoint
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.ReadLine
import com.gru.app.core.model.Reading
import com.gru.app.core.model.ReadingKind
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Reads handwriting when the student asks for it, and only then (plan T8.3.1): one line at a time, in reading order.
 * The sheet is only looked at. Cancelling the caller stops between lines.
 */
class Transcriber(
    private val words: HandwritingRecognitionProvider,
    private val maths: MathRecognitionProvider,
    private val newId: () -> String,
    private val now: () -> Long,
) {
    /**
     * [chosen] limits it to some strokes of [sheet]; drawings and marks are left out. [done] is told how many of how
     * many lines have been read. A line nothing can be made of stays empty.
     */
    suspend fun read(
        sheet: InkSheet,
        kind: ReadingKind,
        chosen: Set<Int>? = null,
        done: (Int, Int) -> Unit = { _, _ -> },
    ): AppResult<Reading> {
        val segments = layout(sheet, chosen).segments.filter { it.kind != SegmentKind.DRAWING }
        val lines = mutableListOf<ReadLine>()
        segments.forEachIndexed { index, segment ->
            currentCoroutineContext().ensureActive()
            done(index, segments.size)
            val strokes = segment.strokes.sorted().map { sheet.strokes[it] }
            val given = strokes.map { stroke -> Stroke(stroke.points.map { StrokePoint(it.x, it.y, it.time.toLong(), it.pressure) }) }
            val result =
                when (kind) {
                    ReadingKind.TEXT -> words.recognize(given, null, "en")
                    ReadingKind.MATHS -> maths.recognize(MathInput.Strokes(given))
                }
            val best: RecognitionCandidate? =
                when (result) {
                    is AppResult.Err -> return result
                    is AppResult.Ok -> result.value.firstOrNull()
                }
            lines +=
                ReadLine(
                    strokes.map { it.startedAt },
                    segment.box,
                    best?.text?.raw.orEmpty(),
                    best?.confidence ?: 0f,
                    best?.uncertain.orEmpty(),
                    paragraph = segment.paragraph,
                )
        }
        val reader = if (kind == ReadingKind.TEXT) TEXT_READER else MATHS_READER
        return AppResult.Ok(Reading(newId(), kind, lines, reader, now()))
    }

    companion object {
        const val TEXT_READER = "ppocrv6-medium"
        const val MATHS_READER = "texteller3-int8"
    }
}
