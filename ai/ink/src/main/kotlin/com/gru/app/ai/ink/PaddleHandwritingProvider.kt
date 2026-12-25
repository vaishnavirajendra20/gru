package com.gru.app.ai.ink

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.gru.app.core.aiapi.Box
import com.gru.app.core.aiapi.HandwritingRecognitionProvider
import com.gru.app.core.aiapi.RecognitionCandidate
import com.gru.app.core.aiapi.Stroke
import com.gru.app.core.aiapi.StrokePoint
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.UntrustedText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer

private const val THREADS = 4
private const val HEIGHT = 48
private const val PEN = 0.05f
private const val WIDEST = 3200
private const val CHANNELS = 3
private const val HALF = 127.5f

/** Characters the reader gives less than this are pointed out to the student. */
private const val SURE = 0.8f

/**
 * PP-OCRv6 medium on ONNX Runtime: one line of handwritten English to text. [recognize] is given the strokes of one
 * line; splitting a page into lines is the caller's work. The model file is null while it is not installed.
 */
class PaddleHandwritingProvider(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val modelFile: () -> File?,
) : HandwritingRecognitionProvider {
    private val assets = context.applicationContext.assets
    private val classes by lazy {
        val listed =
            assets
                .open("ppocrv6-chars.txt")
                .bufferedReader()
                .use { it.readText() }
                .split('\n')
        // The blank first and the space last, as PaddleOCR numbers them.
        listOf("") + listed.dropLast(1) + " "
    }
    private val lock = Mutex()
    private var session: OrtSession? = null

    override suspend fun recognize(
        strokes: List<Stroke>,
        region: Box?,
        language: String,
    ): AppResult<List<RecognitionCandidate>> =
        withContext(dispatcher) {
            lock.withLock {
                val file = modelFile()
                val inside = strokes.within(region)
                when {
                    language != "en" -> AppResult.Err(AppError.UnsupportedFormat)
                    file == null -> AppResult.Err(AppError.ModelMissing).also { close() }
                    inside.isEmpty() -> AppResult.Ok(emptyList())
                    else -> run(file, inside)
                }
            }
        }

    /** Frees the model's memory; the next call loads it again. */
    suspend fun release() = lock.withLock { close() }

    private fun run(
        file: File,
        strokes: List<Stroke>,
    ): AppResult<List<RecognitionCandidate>> =
        try {
            val open = session ?: open(file).also { session = it }
            AppResult.Ok(listOfNotNull(decode(open, picture(strokes, HEIGHT, PEN, WIDEST))))
        } catch (ignored: OrtException) {
            close()
            AppResult.Err(AppError.ModelCorrupt)
        } catch (ignored: OutOfMemoryError) {
            close()
            AppResult.Err(AppError.OutOfMemory)
        }

    private fun open(file: File): OrtSession =
        OrtSession.SessionOptions().use {
            it.setIntraOpNumThreads(THREADS)
            OrtEnvironment.getEnvironment().createSession(file.path, it)
        }

    private fun decode(
        reader: OrtSession,
        picture: Bitmap,
    ): RecognitionCandidate? {
        val pixels = IntArray(picture.width * picture.height)
        picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
        // The picture is grey, so one value serves all three colours.
        val values = FloatArray(pixels.size * CHANNELS)
        for (i in pixels.indices) {
            val value = Color.red(pixels[i]) / HALF - 1f
            for (channel in 0 until CHANNELS) values[channel * pixels.size + i] = value
        }
        val shape = longArrayOf(1, CHANNELS.toLong(), picture.height.toLong(), picture.width.toLong())
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(values), shape).use { input ->
            reader.run(mapOf(reader.inputNames.first() to input)).use { result ->
                val scores = (result[0] as OnnxTensor).floatBuffer
                return ctc(FloatArray(scores.remaining()).also(scores::get), classes)
            }
        }
    }

    private fun close() {
        session?.close()
        session = null
    }
}

private fun holds(
    region: Box,
    point: StrokePoint,
) = point.x in region.left..region.right && point.y in region.top..region.bottom

/** The strokes that have their middle inside [region]; all of them without one. */
private fun List<Stroke>.within(region: Box?): List<Stroke> =
    filter { stroke ->
        stroke.points.isNotEmpty() &&
            (
                region == null ||
                    stroke.points[stroke.points.size / 2].let { it.x in region.left..region.right && it.y in region.top..region.bottom }
            )
    }

/** Greedy CTC: the best class at each step, repeats merged, blanks dropped, the doubtful characters noted. */
internal fun ctc(
    scores: FloatArray,
    classes: List<String>,
): RecognitionCandidate? {
    val text = StringBuilder()
    val doubtful = mutableListOf<IntRange>()
    var sum = 0f
    var count = 0
    var last = 0
    for (step in 0 until scores.size / classes.size) {
        var best = 0
        for (c in 1 until classes.size) if (scores[step * classes.size + c] > scores[step * classes.size + best]) best = c
        if (best != 0 && best != last) {
            val sureness = scores[step * classes.size + best]
            val from = text.length
            text.append(classes[best])
            if (sureness < SURE) {
                val before = doubtful.lastOrNull()
                if (before != null && before.last == from - 1) doubtful.removeAt(doubtful.lastIndex)
                doubtful += (if (before != null && before.last == from - 1) before.first else from) until text.length
            }
            sum += sureness
            count++
        }
        last = best
    }
    if (text.isBlank()) return null
    return RecognitionCandidate(UntrustedText(text.toString()), (sum / count).coerceIn(0f, 1f), doubtful)
}
