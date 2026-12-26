package com.gru.app.ai.speech

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import com.gru.app.core.aiapi.AudioChunk
import com.gru.app.core.aiapi.SpeechRecognitionProvider
import com.gru.app.core.aiapi.TranscriptEvent
import com.gru.app.core.model.AppError
import com.gru.app.core.model.UntrustedText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.abs
import kotlin.math.exp

private const val THREADS = 4
private const val LONGEST = SAMPLE_RATE * 30
private const val FULL_SCALE = 32768f
private const val SILENT = 0.01f
private const val END = 50256
private const val START = 50257L
private const val NO_TIMES = 50362L
private const val MOST_TOKENS = 200
private const val TOKENS_A_SECOND = 8
private const val SPARE_TOKENS = 10
private const val DOUBT = 0.5f
private const val PAST = "past_key_values."
private const val PRESENT = "present."

/**
 * Whisper (base, English) on ONNX Runtime. The audio is held in memory only while it is turned into words, and the
 * model is closed after each use so that it does not sit beside the tutor model. Files are null while not installed.
 */
class WhisperRecognitionProvider(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val encoderFile: () -> File?,
    private val decoderFile: () -> File?,
) : SpeechRecognitionProvider {
    override val offline = true

    private val assets = context.applicationContext.assets
    private val tokens by lazy {
        val json = assets.open("whisper-en-tokens.json").bufferedReader().use { it.readText() }
        WhisperTokens(Json.parseToJsonElement(json).jsonArray.map { it.jsonPrimitive.content })
    }

    override fun transcribe(audio: Flow<AudioChunk>): Flow<TranscriptEvent> =
        flow {
            val encoder = encoderFile()
            val decoder = decoderFile()
            // Checked before listening, so that nothing is recorded that cannot be read.
            if (encoder == null || decoder == null) {
                emit(TranscriptEvent.Failed(AppError.ModelMissing))
                return@flow
            }
            val samples = gathered(audio)
            emit(
                try {
                    if (samples.none { abs(it) > SILENT }) heard(Words("", emptyList()), 0f) else read(encoder, decoder, samples)
                } catch (ignored: OrtException) {
                    TranscriptEvent.Failed(AppError.ModelCorrupt)
                } catch (ignored: OutOfMemoryError) {
                    TranscriptEvent.Failed(AppError.OutOfMemory)
                },
            )
        }.flowOn(dispatcher)

    private suspend fun gathered(audio: Flow<AudioChunk>): FloatArray {
        val samples = FloatArray(LONGEST)
        var length = 0
        audio.collect { chunk ->
            require(chunk.sampleRate == SAMPLE_RATE) { "16 kHz audio is needed" }
            val take = minOf(chunk.samples.size, LONGEST - length)
            for (i in 0 until take) samples[length + i] = chunk.samples[i] / FULL_SCALE
            length += take
        }
        return samples.copyOf(length)
    }

    private fun heard(
        words: Words,
        confidence: Float,
    ) = TranscriptEvent.Final(UntrustedText(words.text), confidence, words.unsure)

    private fun open(file: File): OrtSession =
        OrtSession.SessionOptions().use {
            it.setIntraOpNumThreads(THREADS)
            OrtEnvironment.getEnvironment().createSession(file.path, it)
        }

    private suspend fun read(
        encoder: File,
        decoder: File,
        samples: FloatArray,
    ): TranscriptEvent {
        val environment = OrtEnvironment.getEnvironment()
        val shape = longArrayOf(1, MEL_BANDS.toLong(), MEL_FRAMES.toLong())
        open(encoder).use { listen ->
            open(decoder).use { write ->
                OnnxTensor.createTensor(environment, FloatBuffer.wrap(WhisperFeatures.of(samples)), shape).use { mel ->
                    listen.run(mapOf(listen.inputNames.first() to mel)).use { sound ->
                        val limit = minOf(MOST_TOKENS, samples.size / SAMPLE_RATE * TOKENS_A_SECOND + SPARE_TOKENS)
                        return written(write, sound[0] as OnnxTensor, limit)
                    }
                }
            }
        }
    }

    /** The likeliest token each time, handing back what was already worked out so that each step is small. */
    private suspend fun written(
        decoder: OrtSession,
        sound: OnnxTensor,
        limit: Int,
    ): TranscriptEvent {
        val environment = OrtEnvironment.getEnvironment()
        val empty =
            decoder.inputInfo.filterKeys { it.startsWith(PAST) }.mapValues { (_, node) ->
                val size = (node.info as TensorInfo).shape
                OnnxTensor.createTensor(environment, FloatBuffer.allocate(0), longArrayOf(1, size[1], 0, size[3]))
            }
        val ids = mutableListOf<Int>()
        val sure = mutableListOf<Float>()
        // The first result is kept to the end: it holds what was worked out about the audio.
        var first: OrtSession.Result? = null
        var latest: OrtSession.Result? = null
        try {
            var fed = longArrayOf(START, NO_TIMES)
            while (ids.size < limit) {
                currentCoroutineContext().ensureActive()
                val past =
                    empty.mapValues { (name, blank) ->
                        val key = PRESENT + name.removePrefix(PAST)
                        val from = if (".encoder." in name) first else latest
                        from?.let { it.get(key).get() as OnnxTensor } ?: blank
                    }
                val result = step(decoder, sound, fed, past, first != null)
                if (first == null) {
                    first = result
                } else if (latest !== first) {
                    latest?.close()
                }
                latest = result
                val (token, probability) = likeliest(result[0] as OnnxTensor, fed.size)
                if (token == END) break
                ids.add(token)
                sure.add(probability)
                fed = longArrayOf(token.toLong())
            }
        } finally {
            if (latest !== first) latest?.close()
            first?.close()
            empty.values.forEach(OnnxTensor::close)
        }
        return heard(tokens.words(ids, sure, DOUBT), sure.average().toFloat().takeUnless { it.isNaN() } ?: 0f)
    }

    private fun step(
        decoder: OrtSession,
        sound: OnnxTensor,
        fed: LongArray,
        past: Map<String, OnnxTensor>,
        cached: Boolean,
    ): OrtSession.Result {
        val environment = OrtEnvironment.getEnvironment()
        val flag = ByteBuffer.allocateDirect(1).put(0, if (cached) 1 else 0)
        OnnxTensor.createTensor(environment, LongBuffer.wrap(fed), longArrayOf(1, fed.size.toLong())).use { ids ->
            OnnxTensor.createTensor(environment, flag, longArrayOf(1), OnnxJavaType.BOOL).use { use ->
                val inputs = past + mapOf("input_ids" to ids, "encoder_hidden_states" to sound, "use_cache_branch" to use)
                return decoder.run(inputs)
            }
        }
    }
}

/** The likeliest word token after [length] inputs, with its share of the probability among words and the end. */
private fun likeliest(
    logits: OnnxTensor,
    length: Int,
): Pair<Int, Float> {
    val buffer = logits.floatBuffer
    val vocabulary = buffer.remaining() / length
    val last = FloatArray(END + 1)
    buffer.position(vocabulary * (length - 1))
    buffer.get(last)
    var at = 0
    for (i in last.indices) if (last[i] > last[at]) at = i
    var total = 0.0
    for (value in last) total += exp((value - last[at]).toDouble())
    return at to (1 / total).toFloat()
}
