package com.gru.app.ai.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.gru.app.core.aiapi.Box
import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.aiapi.OcrProvider
import com.gru.app.core.aiapi.TextBlock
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
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.ceil

private const val THREADS = 4
private const val CHARACTERS = "en-ppocrv5-chars.txt"

/** The longer side of the page as the detector sees it (the model's own setting); lines are read at full size. */
private const val DETECT_SIDE = 960
private const val STRIDE = 32
private const val LINE_HEIGHT = 48
private const val MAX_LINE_WIDTH = 2400

// ImageNet statistics, applied in BGR order as PaddleOCR does.
private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
private val DEVIATION = floatArrayOf(0.229f, 0.224f, 0.225f)
private val HALF = floatArrayOf(0.5f, 0.5f, 0.5f)

/**
 * PP-OCRv5 mobile on ONNX Runtime: one network finds the lines of a page, the other reads each line. English only.
 * The model files are null while they are not installed.
 */
class PaddleOcrProvider(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val detectorFile: () -> File?,
    private val readerFile: () -> File?,
) : OcrProvider {
    private val assets = context.applicationContext.assets
    private val decoder by lazy {
        CtcDecoder(
            assets
                .open(CHARACTERS)
                .bufferedReader()
                .readLines()
                .filter { it.isNotEmpty() },
        )
    }
    private val lock = Mutex()
    private var sessions: Pair<OrtSession, OrtSession>? = null

    override suspend fun recognize(
        image: ImageRef,
        languages: Set<String>,
    ): AppResult<List<TextBlock>> =
        withContext(dispatcher) {
            lock.withLock {
                val detector = detectorFile()
                val reader = readerFile()
                when {
                    languages.any { it != "en" } -> {
                        AppResult.Err(AppError.UnsupportedFormat)
                    }

                    detector == null || reader == null -> {
                        close()
                        AppResult.Err(AppError.ModelMissing)
                    }

                    else -> {
                        run(image, detector, reader)
                    }
                }
            }
        }

    override suspend fun release() = lock.withLock { close() }

    private suspend fun run(
        image: ImageRef,
        detector: File,
        reader: File,
    ): AppResult<List<TextBlock>> =
        try {
            val page = BitmapFactory.decodeFile(image.path)
            if (page == null) {
                AppResult.Err(AppError.FileUnreadable)
            } else {
                val (detect, read) = sessions ?: (open(detector) to open(reader)).also { sessions = it }
                AppResult.Ok(
                    lines(detect, page).mapNotNull { box ->
                        currentCoroutineContext().ensureActive()
                        read(read, page, box)
                    },
                )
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

    /** The lines of [page] in its own pixels, top to bottom. */
    private fun lines(
        detector: OrtSession,
        page: Bitmap,
    ): List<Box> {
        val scale = minOf(1f, DETECT_SIDE.toFloat() / maxOf(page.width, page.height))
        val width = side(page.width * scale)
        val height = side(page.height * scale)
        val small = Bitmap.createScaledBitmap(page, width, height, true)
        val map = infer(detector, small, MEAN, DEVIATION)
        val sx = page.width.toFloat() / width
        val sy = page.height.toFloat() / height
        return TextRegions
            .find(map, width, height)
            .map { Box(it.left * sx, it.top * sy, it.right * sx, it.bottom * sy) }
            .sortedWith(compareBy({ it.top }, { it.left }))
    }

    private fun read(
        reader: OrtSession,
        page: Bitmap,
        box: Box,
    ): TextBlock? {
        val left = box.left.toInt().coerceIn(0, page.width - 1)
        val top = box.top.toInt().coerceIn(0, page.height - 1)
        val width = (box.right.toInt() - left).coerceIn(1, page.width - left)
        val height = (box.bottom.toInt() - top).coerceIn(1, page.height - top)
        val line = Bitmap.createBitmap(page, left, top, width, height)
        val scaled = ceil(LINE_HEIGHT * width / height.toFloat()).toInt().coerceIn(LINE_HEIGHT, MAX_LINE_WIDTH)
        val found = decoder.decode(infer(reader, Bitmap.createScaledBitmap(line, scaled, LINE_HEIGHT, true), HALF, HALF))
        if (found.text.isEmpty()) return null
        return TextBlock(UntrustedText(found.text), box, found.confidence)
    }

    private fun infer(
        session: OrtSession,
        bitmap: Bitmap,
        mean: FloatArray,
        deviation: FloatArray,
    ): FloatArray {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val values = FloatArray(pixels.size * mean.size)
        for (i in pixels.indices) {
            for (channel in mean.indices) {
                // Blue is the lowest byte of a pixel, so this walks blue, green, red.
                val value = (pixels[i] shr (channel * Byte.SIZE_BITS) and 0xFF) / 255f
                values[channel * pixels.size + i] = (value - mean[channel]) / deviation[channel]
            }
        }
        val shape = longArrayOf(1, mean.size.toLong(), height.toLong(), width.toLong())
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(values), shape).use { input ->
            session.run(mapOf(session.inputNames.first() to input)).use { result ->
                val buffer = (result[0] as OnnxTensor).floatBuffer
                return FloatArray(buffer.remaining()).also(buffer::get)
            }
        }
    }

    private fun side(length: Float) = maxOf(1, (length / STRIDE).toInt() + if (length % STRIDE > 0) 1 else 0) * STRIDE

    private fun close() {
        sessions?.toList()?.forEach(OrtSession::close)
        sessions = null
    }
}
