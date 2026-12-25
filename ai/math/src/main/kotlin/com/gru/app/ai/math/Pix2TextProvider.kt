package com.gru.app.ai.math

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.gru.app.core.aiapi.Box
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.RecognitionCandidate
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

private const val THREADS = 4
private const val SIDE = 384
private const val CHANNELS = 3
private const val START = 1L
private const val END = 2
private const val MAX_TOKENS = 200
private const val HALF = 127.5f

// A lone line is very wide; the model does better with white around it than stretched to a square.
private const val WIDEST = 3

/**
 * Pix2Text-MFR 1.5 on ONNX Runtime: a picture of one printed formula to LaTeX. The model files are null while they
 * are not installed. Handwritten strokes are not read.
 */
class Pix2TextProvider(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val encoderFile: () -> File?,
    private val decoderFile: () -> File?,
) : MathRecognitionProvider {
    private val assets = context.applicationContext.assets
    private val tokens by lazy {
        val json = assets.open("pix2text-tokens.json").bufferedReader().use { it.readText() }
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
                    input !is MathInput.Image -> {
                        AppResult.Err(AppError.UnsupportedFormat)
                    }

                    encoder == null || decoder == null -> {
                        close()
                        AppResult.Err(AppError.ModelMissing)
                    }

                    else -> {
                        run(input, encoder, decoder)
                    }
                }
            }
        }

    override suspend fun release() = lock.withLock { close() }

    private suspend fun run(
        input: MathInput.Image,
        encoder: File,
        decoder: File,
    ): AppResult<List<RecognitionCandidate>> =
        try {
            val picture = BitmapFactory.decodeFile(input.image.path)
            if (picture == null) {
                AppResult.Err(AppError.FileUnreadable)
            } else {
                val (encode, decode) = sessions ?: (open(encoder) to open(decoder)).also { sessions = it }
                AppResult.Ok(listOfNotNull(read(encode, decode, prepared(picture, input.region))))
            }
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

    /** The [region] of [picture] on a white sheet no wider than three times its height, at the model's size. */
    private fun prepared(
        picture: Bitmap,
        region: Box?,
    ): Bitmap {
        val whole = Rect(0, 0, picture.width, picture.height)
        val from =
            region
                ?.let { Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
                ?.takeIf { it.intersect(whole) }
                ?: whole
        val width = maxOf(from.width(), from.height() * WIDEST)
        val height = maxOf(from.height(), width / WIDEST)
        val sheet = createBitmap(width, height)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)
        val left = (width - from.width()) / 2
        val top = (height - from.height()) / 2
        canvas.drawBitmap(picture, from, Rect(left, top, left + from.width(), top + from.height()), Paint(Paint.FILTER_BITMAP_FLAG))
        return sheet.scale(SIDE, SIDE)
    }

    private suspend fun read(
        encoder: OrtSession,
        decoder: OrtSession,
        picture: Bitmap,
    ): RecognitionCandidate? {
        val environment = OrtEnvironment.getEnvironment()
        val shape = longArrayOf(1, CHANNELS.toLong(), SIDE.toLong(), SIDE.toLong())
        OnnxTensor.createTensor(environment, FloatBuffer.wrap(values(picture)), shape).use { pixels ->
            encoder.run(mapOf("pixel_values" to pixels)).use { encoded ->
                return written(decoder, encoded[0] as OnnxTensor)
            }
        }
    }

    /** One token after another, the likeliest each time, until the model says it is done. */
    private suspend fun written(
        decoder: OrtSession,
        picture: OnnxTensor,
    ): RecognitionCandidate? {
        val ids = mutableListOf(START)
        var sure = 0f
        var next = -1
        while (next != END && ids.size <= MAX_TOKENS) {
            currentCoroutineContext().ensureActive()
            val (best, probability) = step(decoder, picture, ids)
            next = best
            sure += probability
            ids += best.toLong()
        }
        val latex = tokens.latex(ids.map { it.toInt() })
        val confidence = sure / (ids.size - 1)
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
                return best(result[0] as OnnxTensor, ids.size)
            }
        }
    }

    /** The likeliest next token after [length] of them, with its share of the probability. */
    private fun best(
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

    private fun values(picture: Bitmap): FloatArray {
        val pixels = IntArray(SIDE * SIDE)
        picture.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        val values = FloatArray(pixels.size * CHANNELS)
        for (i in pixels.indices) {
            val channels = intArrayOf(Color.red(pixels[i]), Color.green(pixels[i]), Color.blue(pixels[i]))
            // Scaled to -1..1, red first.
            for (channel in 0 until CHANNELS) values[channel * pixels.size + i] = channels[channel] / HALF - 1f
        }
        return values
    }

    private fun close() {
        sessions?.toList()?.forEach(OrtSession::close)
        sessions = null
    }
}
