package com.gru.app.ai.math

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.RecognitionCandidate
import com.gru.app.core.aiapi.Stroke
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.UntrustedText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.exp
import kotlin.math.roundToInt

private const val THREADS = 4
private const val DRAWN_HEIGHT = 384
private const val PEN = 0.018f
private const val DRAWN_WIDEST = 2400
private const val SIDE = 448
private const val MEAN = 0.9545467f
private const val DEVIATION = 0.15394445f
private const val START_AND_END = 2
private const val MAX_TOKENS = 200

/** A run of this many tokens written this often over again is the reader going round in a circle. */
private const val CIRCLE = 6
private const val TURNS = 3
private const val LOST = 0.2f

/**
 * TexTeller 3 (int8) on ONNX Runtime: handwritten maths, as strokes, to LaTeX. The model files are null while they are
 * not installed.
 */
class TexTellerProvider(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val encoderFile: () -> File?,
    private val decoderFile: () -> File?,
) : MathRecognitionProvider {
    private val assets = context.applicationContext.assets
    private val tokens by lazy {
        val json = assets.open("texteller-tokens.json").bufferedReader().use { it.readText() }
        FormulaTokens(Json.parseToJsonElement(json).jsonArray.map { it.jsonPrimitive.content })
    }
    private val lock = Mutex()
    private var sessions: Pair<OrtSession, OrtSession>? = null

    override suspend fun recognize(input: MathInput): AppResult<List<RecognitionCandidate>> =
        withContext(dispatcher) {
            lock.withLock {
                val encoder = encoderFile()
                val decoder = decoderFile()
                when {
                    input !is MathInput.Strokes -> AppResult.Err(AppError.UnsupportedFormat)
                    encoder == null || decoder == null -> AppResult.Err(AppError.ModelMissing).also { close() }
                    input.strokes.all { it.points.isEmpty() } -> AppResult.Ok(emptyList())
                    else -> run(input.strokes, encoder, decoder)
                }
            }
        }

    override suspend fun release() = lock.withLock { close() }

    private suspend fun run(
        strokes: List<Stroke>,
        encoder: File,
        decoder: File,
    ): AppResult<List<RecognitionCandidate>> =
        try {
            val (encode, decode) = sessions ?: (open(encoder) to open(decoder)).also { sessions = it }
            AppResult.Ok(listOfNotNull(read(encode, decode, strokes)))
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

    /** One grey channel, the longer side at the model's size, the rest white. */
    private fun values(strokes: List<Stroke>): FloatArray {
        val drawn = picture(strokes, DRAWN_HEIGHT, PEN, DRAWN_WIDEST)
        val scale = SIDE.toFloat() / maxOf(drawn.width, drawn.height)
        val square = createBitmap(SIDE, SIDE)
        val canvas = Canvas(square)
        canvas.drawColor(Color.WHITE)
        val target = Rect(0, 0, (drawn.width * scale).roundToInt(), (drawn.height * scale).roundToInt())
        canvas.drawBitmap(drawn, null, target, Paint(Paint.FILTER_BITMAP_FLAG))
        return grey(square)
    }

    private fun grey(square: Bitmap): FloatArray {
        val pixels = IntArray(SIDE * SIDE)
        square.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        return FloatArray(pixels.size) { (Color.red(pixels[it]) / Color.red(Color.WHITE).toFloat() - MEAN) / DEVIATION }
    }

    private suspend fun read(
        encoder: OrtSession,
        decoder: OrtSession,
        strokes: List<Stroke>,
    ): RecognitionCandidate? {
        val environment = OrtEnvironment.getEnvironment()
        val shape = longArrayOf(1, 1, SIDE.toLong(), SIDE.toLong())
        OnnxTensor.createTensor(environment, FloatBuffer.wrap(values(strokes)), shape).use { pixels ->
            encoder.run(mapOf(encoder.inputNames.first() to pixels)).use { encoded ->
                return written(decoder, encoded[0] as OnnxTensor)
            }
        }
    }

    /** One token after another, the likeliest each time, until the model says it is done or goes round in a circle. */
    private suspend fun written(
        decoder: OrtSession,
        picture: OnnxTensor,
    ): RecognitionCandidate? {
        val ids = mutableListOf(START_AND_END.toLong())
        var sure = 0f
        var circled = false
        do {
            currentCoroutineContext().ensureActive()
            val (next, probability) = step(decoder, picture, ids)
            sure += probability
            ids += next.toLong()
            circled = goesRound(ids)
        } while (next != START_AND_END && !circled && ids.size <= MAX_TOKENS)
        val latex =
            tokens
                .latex(ids.map { it.toInt() })
                .replace("\\[", "")
                .replace("\\]", "")
                .trim()
        val confidence = if (circled) LOST else sure / (ids.size - 1)
        return RecognitionCandidate(UntrustedText(latex), confidence.coerceIn(0f, 1f)).takeIf { latex.isNotEmpty() }
    }

    private fun step(
        decoder: OrtSession,
        picture: OnnxTensor,
        ids: List<Long>,
    ): Pair<Int, Float> {
        val shape = longArrayOf(1, ids.size.toLong())
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), LongBuffer.wrap(ids.toLongArray()), shape).use { written ->
            decoder.run(mapOf("input_ids" to written, "encoder_hidden_states" to picture)).use { result ->
                return likeliest(result[0] as OnnxTensor, ids.size)
            }
        }
    }

    private fun close() {
        sessions?.toList()?.forEach(OrtSession::close)
        sessions = null
    }
}

/** The likeliest next token after [length] of them, with its share of the probability. */
private fun likeliest(
    logits: OnnxTensor,
    length: Int,
): Pair<Int, Float> {
    val buffer = logits.floatBuffer
    val vocabulary = buffer.remaining() / length
    val last = FloatArray(vocabulary)
    buffer.position(vocabulary * (length - 1))
    buffer.get(last)
    var at = 0
    for (i in last.indices) if (last[i] > last[at]) at = i
    var total = 0.0
    for (value in last) total += exp((value - last[at]).toDouble())
    return at to (1 / total).toFloat()
}

internal fun goesRound(ids: List<Long>): Boolean =
    (1..CIRCLE).any { length ->
        val span = length * (TURNS + 1)
        ids.size > span && (ids.size - span until ids.size - length).all { ids[it] == ids[it + length] }
    }
