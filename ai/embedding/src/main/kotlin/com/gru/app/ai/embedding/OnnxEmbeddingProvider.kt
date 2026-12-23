package com.gru.app.ai.embedding

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ModelAsset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.LongBuffer
import kotlin.math.sqrt

private const val DIMENSIONS = 384
private const val MAX_TOKENS = 512
private const val THREADS = 2

/** The start and end tokens. */
private const val MARKERS = 2
private const val VOCABULARY = "minilm-vocab.txt"

/**
 * all-MiniLM-L6-v2 on ONNX Runtime: the mean of the token vectors, scaled to length 1. The model uses no query
 * prefix, so [EmbedKind] changes nothing. [modelFile] gives null while the model is not installed.
 */
class OnnxEmbeddingProvider(
    context: Context,
    asset: ModelAsset,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** The version of the file [modelFile] gives, which may be an older one than [asset]. */
    private val installedVersion: () -> String = { asset.version },
    private val modelFile: () -> File?,
) : EmbeddingProvider {
    override val modelId = asset.id
    override val modelVersion get() = installedVersion()
    override val dimensions = DIMENSIONS
    override val maxTokens = MAX_TOKENS

    private val assets = context.applicationContext.assets
    private val tokenizer by lazy { WordPieceTokenizer(assets.open(VOCABULARY).bufferedReader().readLines()) }
    private val lock = Mutex()
    private var session: OrtSession? = null
    private var opened: File? = null

    override fun countTokens(text: String) = tokenizer.encode(text, Int.MAX_VALUE).size - MARKERS

    override suspend fun embed(
        texts: List<String>,
        kind: EmbedKind,
    ): AppResult<List<FloatArray>> =
        withContext(dispatcher) {
            lock.withLock {
                val file = modelFile()
                if (file == null) {
                    close()
                    AppResult.Err(AppError.ModelMissing)
                } else {
                    run(file, texts)
                }
            }
        }

    override suspend fun release() = lock.withLock { close() }

    private suspend fun run(
        file: File,
        texts: List<String>,
    ): AppResult<List<FloatArray>> =
        try {
            if (file != opened) close()
            val open =
                session ?: open(file).also {
                    session = it
                    opened = file
                }
            AppResult.Ok(
                texts.map {
                    currentCoroutineContext().ensureActive()
                    one(open, it)
                },
            )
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
            // Without this, int8 sums saturate on x86 without VNNI and vectors drift (D-034). No effect on ARM.
            it.addConfigEntry("session.x64quantprecision", "1")
            OrtEnvironment.getEnvironment().createSession(file.path, it)
        }

    private fun one(
        session: OrtSession,
        text: String,
    ): FloatArray {
        val ids = tokenizer.encode(text, MAX_TOKENS)
        val environment = OrtEnvironment.getEnvironment()
        val shape = longArrayOf(1, ids.size.toLong())

        fun tensor(value: (Int) -> Long) = OnnxTensor.createTensor(environment, LongBuffer.wrap(LongArray(ids.size, value)), shape)

        tensor { ids[it].toLong() }.use { input ->
            tensor { 1 }.use { mask ->
                tensor { 0 }.use { types ->
                    val inputs = mapOf("input_ids" to input, "attention_mask" to mask, "token_type_ids" to types)
                    session.run(inputs).use { return pool((it[0] as OnnxTensor), ids.size) }
                }
            }
        }
    }

    /** One text at a time means there is no padding, so every token counts in the mean. */
    private fun pool(
        output: OnnxTensor,
        tokens: Int,
    ): FloatArray {
        val values = output.floatBuffer
        val sum = FloatArray(DIMENSIONS)
        repeat(tokens) { for (d in 0 until DIMENSIONS) sum[d] += values.get() }
        val length = sqrt(sum.fold(0f) { total, v -> total + v * v })
        for (d in sum.indices) sum[d] /= length
        return sum
    }

    private fun close() {
        session?.close()
        session = null
        opened = null
    }
}
