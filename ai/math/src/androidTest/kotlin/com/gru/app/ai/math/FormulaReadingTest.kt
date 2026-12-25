package com.gru.app.ai.math

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.common.AppResult
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * How well the formula reader copies the rendered formulas in the assets, and how long it takes. Skipped unless the two
 * model files are pushed to /data/local/tmp.
 */
class FormulaReadingTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** Braces, spacing and the two ways of naming a function do not change what a formula says. */
    private fun plain(latex: String) =
        latex
            .replace(Regex("""\\operatorname \{ (\w) (\w) (\w) \}"""), "\\\\$1$2$3")
            .replace(Regex("""\\[!,;:]|[{}\s]"""), "")

    @Test
    fun renderedFormulasAreCopied() =
        runBlocking {
            val encoder = File("/data/local/tmp/gru-math-encoder.onnx")
            val decoder = File("/data/local/tmp/gru-math-decoder.onnx")
            assumeTrue("models not pushed", encoder.canRead() && decoder.canRead())
            val provider = Pix2TextProvider(instrumentation.targetContext, encoderFile = { encoder }, decoderFile = { decoder })
            val truth =
                JSONArray(
                    instrumentation.context.assets
                        .open("truth.json")
                        .bufferedReader()
                        .readText(),
                )
            var right = 0
            val times = mutableListOf<Long>()
            for (i in 0 until truth.length()) {
                val name = "%02d.png".format(i)
                val picture = File(instrumentation.targetContext.cacheDir, name)
                instrumentation.context.assets
                    .open(name)
                    .use { from -> picture.outputStream().use { from.copyTo(it) } }
                val start = System.nanoTime()
                val made = provider.recognize(MathInput.Image(ImageRef(picture.path, 0, 0)))
                times += (System.nanoTime() - start) / 1_000_000
                val latex =
                    (made as AppResult.Ok)
                        .value
                        .firstOrNull()
                        ?.text
                        ?.raw
                        .orEmpty()
                if (plain(latex) == plain(truth.getString(i))) right++ else println("FORMULA miss ${truth.getString(i)} => $latex")
            }
            times.sort()
            println("FORMULA right=$right of=${truth.length()} p50=${times[times.size / 2]} ms max=${times.last()} ms")
            provider.release()
            assertTrue("fewer than 8 in 10 copied", right * 10 >= truth.length() * 8)
        }
}
