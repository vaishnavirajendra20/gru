package com.gru.app.ai.speech

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.AudioChunk
import com.gru.app.core.aiapi.TranscriptEvent
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val HEADER = 44

/**
 * Whether the device writes the same words as `tools/eval_speech.py`, and how long it takes. Skipped unless the two
 * model files and `tools/push_speech_check.py`'s recordings are on the device.
 */
class SpeechReadingTest {
    private val folder = File("/data/local/tmp/gru-speech")

    private fun words(text: String) =
        text
            .lowercase()
            .split(Regex("[^a-z0-9']+"))
            .filter(String::isNotBlank)

    /** 16 kHz mono 16-bit wav with the plain 44-byte header. */
    private fun chunk(file: File): AudioChunk {
        val bytes = file.readBytes()
        val data = ByteBuffer.wrap(bytes, HEADER, bytes.size - HEADER).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return AudioChunk(ShortArray(data.remaining()).also { data.get(it) }, SAMPLE_RATE)
    }

    @Test
    fun recordingsAreReadAsTheReferenceReadsThem() =
        runBlocking {
            val encoder = File(folder, "encoder.onnx")
            val decoder = File(folder, "decoder.onnx")
            assumeTrue("models not pushed", encoder.canRead() && decoder.canRead())
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val provider = WhisperRecognitionProvider(context, encoderFile = { encoder }, decoderFile = { decoder })
            val expected = File(folder, "expected.tsv").readLines().map { it.split('\t') }
            var same = 0
            val times = mutableListOf<Long>()
            for ((name, reference) in expected) {
                val audio = chunk(File(folder, name))
                val start = System.nanoTime()
                val last = provider.transcribe(flowOf(audio)).toList().last()
                times += (System.nanoTime() - start) / 1_000_000
                val heard = (last as TranscriptEvent.Final).text.raw
                if (words(heard) == words(reference)) same++ else println("SPEECH differs $name: $reference => $heard")
            }
            times.sort()
            println("SPEECH same=$same of=${expected.size} p50=${times[times.size / 2]} ms max=${times.last()} ms")
            assertTrue("fewer than 9 in 10 as the reference", same * 10 >= expected.size * 9)
        }
}
