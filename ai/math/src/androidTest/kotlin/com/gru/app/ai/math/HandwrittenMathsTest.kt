package com.gru.app.ai.math

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.aiapi.Stroke
import com.gru.app.core.aiapi.StrokePoint
import com.gru.app.core.common.AppResult
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Reads real handwritten maths on the device and logs what was read, for `tools/hw_device_check.py` to score. Skipped
 * where the model and the samples have not been pushed to /data/local/tmp.
 */
class HandwrittenMathsTest {
    private val encoder = File("/data/local/tmp/gru-hw-maths-encoder.onnx")
    private val decoder = File("/data/local/tmp/gru-hw-maths-decoder.onnx")
    private val samples = File("/data/local/tmp/gru-hw-maths.txt")

    @Test
    fun readsTheSamples() =
        runBlocking {
            assumeTrue(encoder.isFile && decoder.isFile && samples.isFile)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val reader = TexTellerProvider(context, encoderFile = { encoder }, decoderFile = { decoder })
            samples.readLines().forEachIndexed { number, row ->
                val strokes =
                    row.split('|').map { stroke ->
                        Stroke(
                            stroke.split(';').map { point ->
                                point.split(',').let { StrokePoint(it[0].toFloat(), it[1].toFloat(), 0, 1f) }
                            },
                        )
                    }
                val began = System.nanoTime()
                val read = (reader.recognize(MathInput.Strokes(strokes)) as AppResult.Ok).value.firstOrNull()
                val took = (System.nanoTime() - began) / 1_000_000
                // The panel asks the student to look at a line that is unreadable, unsure in places or unsure overall.
                val asked = read == null || read.uncertain.isNotEmpty() || read.confidence < 0.85f
                Log.i("HwRead", "$number\t$took\t${if (asked) 1 else 0}\t${read?.text?.raw.orEmpty()}")
            }
            reader.release()
        }
}
