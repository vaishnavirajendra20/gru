package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.math.Pix2TextProvider
import com.gru.app.ai.ocr.PaddleOcrProvider
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.ingestion.AndroidPageImages
import com.gru.app.core.ingestion.PageReader
import com.gru.app.core.ingestion.ParsedPage
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.Latex
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * How many equations of a scanned page come out right, with and without the formula reader (plan T6.6.3). The page is
 * computer-drawn. Needs the reading models and the two formula models in /data/local/tmp and is skipped without them.
 */
class EquationPageTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    /** Spacing and brackets are written differently by different readers; the rest has to agree. */
    private fun plain(text: String) = text.replace(Regex("""[\s()]"""), "")

    @Test
    fun equationsOfAScannedPage() =
        runBlocking {
            val detector = File("/data/local/tmp/gru-ocr-det.onnx")
            val recogniser = File("/data/local/tmp/gru-ocr-rec.onnx")
            val encoder = File("/data/local/tmp/gru-math-encoder.onnx")
            val decoder = File("/data/local/tmp/gru-math-decoder.onnx")
            assumeTrue("models not pushed", listOf(detector, recogniser, encoder, decoder).all { it.canRead() })
            val folder = File(context.cacheDir, "equation-page").apply { mkdirs() }
            val files = FileStore(folder).also { it.ensureLayout() }
            val page = File(folder, "page.png")
            instrumentation.context.assets
                .open("equation-page.png")
                .use { from -> page.outputStream().use { from.copyTo(it) } }
            val truth =
                JSONArray(
                    instrumentation.context.assets
                        .open("equation-page.json")
                        .bufferedReader()
                        .readText(),
                )
            val wanted = (0 until truth.length()).map { plain(Latex.symbols(truth.getString(it))) }
            val ocr = PaddleOcrProvider(context, detectorFile = { detector }, readerFile = { recogniser })
            val formulas = Pix2TextProvider(context, encoderFile = { encoder }, decoderFile = { decoder })

            suspend fun read(
                name: String,
                reader: MathRecognitionProvider?,
            ): Int {
                val pages = PageReader(AndroidPageImages(files), ocr, reader)
                val start = System.currentTimeMillis()
                val read = pages.read("d", DocumentType.IMAGE, listOf(page), 1, ParsedPage("", pictures = 1f))
                val took = System.currentTimeMillis() - start
                val lines =
                    read.page.text
                        .lines()
                        .map(::plain)
                val right = wanted.count { it in lines }
                val latex = read.blocks.count { it.type == BlockType.FORMULA && it.latex != null }
                println("EQUATIONS reader=$name right=$right of=${wanted.size} withLatex=$latex ms=$took")
                println("EQUATIONS text reader=$name ${read.page.text.replace("\n", " // ")}")
                return right
            }

            val without = read("lines", null)
            val with = read("formulas", formulas)
            ocr.release()
            formulas.release()
            assertTrue("the formula reader made it worse: $with < $without", with >= without)
        }
}
