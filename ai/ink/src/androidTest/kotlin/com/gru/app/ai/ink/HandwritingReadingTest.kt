package com.gru.app.ai.ink

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.Stroke
import com.gru.app.core.aiapi.StrokePoint
import com.gru.app.core.common.AppResult
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Reads real handwriting on the device and logs what was read, for `tools/hw_device_check.py` to score. Skipped where
 * the model and the samples have not been pushed to /data/local/tmp.
 */
class HandwritingReadingTest {
    private val model = File("/data/local/tmp/gru-hw-words.onnx")
    private val samples = File("/data/local/tmp/gru-hw-words.txt")

    @Test
    fun readsTheSamples() =
        runBlocking {
            assumeTrue(model.isFile && samples.isFile)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val reader = PaddleHandwritingProvider(context) { model }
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
                val read = (reader.recognize(strokes, null, "en") as AppResult.Ok).value.firstOrNull()
                val took = (System.nanoTime() - began) / 1_000_000
                // The panel asks the student to look at a line that is unreadable, unsure in places or unsure overall.
                val asked = read == null || read.uncertain.isNotEmpty() || read.confidence < 0.85f
                Log.i("HwRead", "$number\t$took\t${if (asked) 1 else 0}\t${read?.text?.raw.orEmpty()}")
            }
            reader.release()
        }
}
