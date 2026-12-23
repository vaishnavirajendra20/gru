package com.gru.app.benchmark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Debug
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.ocr.PaddleOcrProvider
import com.gru.app.core.ingestion.AndroidPageImages
import com.gru.app.core.ingestion.PageReader
import com.gru.app.core.ingestion.ParsedPage
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.ingestion.ReadPage
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.DocumentType
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random

private const val TAG = "OCR"
private const val WIDTH = 1240
private const val HEIGHT = 1754

/**
 * Reading accuracy on pages drawn from the seed passages (plan Part 3.2). They are computer-drawn, not real scans.
 * Needs the two reading models at /data/local/tmp/gru-ocr-det.onnx and gru-ocr-rec.onnx and is skipped without them.
 */
class OcrSeedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "ocr-seed").apply { mkdirs() }
    private val files = FileStore(folder).also { it.ensureLayout() }

    private fun paint(serif: Boolean) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 26f
            typeface = if (serif) Typeface.SERIF else Typeface.SANS_SERIF
        }

    private fun sheet(draw: Canvas.() -> Unit): Bitmap {
        val page = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        page.eraseColor(Color.WHITE)
        Canvas(page).draw()
        return page
    }

    /** Wraps [text] into [width] and returns the height reached. */
    private fun Canvas.paragraph(
        text: String,
        x: Float,
        top: Float,
        width: Float,
        paint: Paint,
    ): Float {
        var y = top
        var line = ""
        for (word in text.split(' ')) {
            val longer = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(longer) > width) {
                drawText(line, x, y, paint)
                y += 40f
                line = word
            } else {
                line = longer
            }
        }
        drawText(line, x, y, paint)
        return y + 70f
    }

    /** A tilted, small, blurred, noisy, grey and compressed copy, like a poor scan. */
    private fun degrade(
        page: Bitmap,
        random: Random,
        scale: Float,
        noiseRange: Float,
    ): Bitmap {
        val angle = (1f + random.nextFloat() * 1.5f) * if (random.nextBoolean()) 1 else -1
        val turned =
            sheet { drawBitmap(page, Matrix().apply { postRotate(angle, WIDTH / 2f, HEIGHT / 2f) }, Paint(Paint.FILTER_BITMAP_FLAG)) }
        val small = Bitmap.createScaledBitmap(turned, (WIDTH * scale).toInt(), (HEIGHT * scale).toInt(), true)
        val pixels = IntArray(small.width * small.height)
        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        for (i in pixels.indices) {
            val noise = (random.nextFloat() + random.nextFloat() + random.nextFloat() - 1.5f) * noiseRange
            val grey = (Color.green(pixels[i]) * 0.7f + 40 + noise).toInt().coerceIn(0, 255)
            pixels[i] = Color.rgb(grey, grey, grey)
        }
        val noisy = Bitmap.createBitmap(pixels, small.width, small.height, Bitmap.Config.ARGB_8888)
        val jpeg = ByteArrayOutputStream().also { noisy.compress(Bitmap.CompressFormat.JPEG, 45, it) }.toByteArray()
        return android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
    }

    private fun save(
        page: Bitmap,
        name: String,
    ): File = File(folder, name).also { file -> file.outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    private fun distance(
        a: List<Any>,
        b: List<Any>,
    ): Int {
        var row = IntArray(b.size + 1) { it }
        for (i in a.indices) {
            val next = IntArray(b.size + 1)
            next[0] = i + 1
            for (j in b.indices) next[j + 1] = minOf(next[j] + 1, row[j + 1] + 1, row[j] + if (a[i] == b[j]) 0 else 1)
            row = next
        }
        return row[b.size]
    }

    private fun words(text: String) = text.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }

    private fun rates(
        got: String,
        want: String,
    ): Pair<Double, Double> {
        val a = words(got).joinToString(" ").lowercase()
        val b = words(want).joinToString(" ").lowercase()
        return distance(a.toList(), b.toList()).toDouble() / b.length to distance(words(got), words(want)).toDouble() / words(want).size
    }

    @Test
    fun readTheSeedPages() =
        runBlocking {
            val detector = File("/data/local/tmp/gru-ocr-det.onnx")
            val recogniser = File("/data/local/tmp/gru-ocr-rec.onnx")
            assumeTrue("reading models not pushed", detector.canRead() && recogniser.canRead())
            val ocr = PaddleOcrProvider(context, detectorFile = { detector }, readerFile = { recogniser })
            val reader = PageReader(AndroidPageImages(files), ocr)
            val passages =
                InstrumentationRegistry
                    .getInstrumentation()
                    .context.assets
                    .open("seed-docs/v1/passages.jsonl")
                    .bufferedReader()
                    .readLines()
                    .filter { it.isNotBlank() }
                    .map { JSONObject(it).getString("text").split(Regex("\\s+")).joinToString(" ") }
            var slowest = 0L
            var total = 0L
            var pages = 0

            suspend fun read(file: File): ReadPage {
                val begin = SystemClock.elapsedRealtime()
                val result = reader.read("seed", DocumentType.IMAGE, listOf(file), 1, ParsedPage("", pictures = 1f))
                val took = SystemClock.elapsedRealtime() - begin
                slowest = maxOf(slowest, took)
                total += took
                pages++
                return result
            }

            val pssBefore = Debug.getPss()
            val samples = passages.filterIndexed { i, _ -> i % 2 == 0 }.chunked(3).take(8)
            val worst = mutableMapOf<String, Double>()
            for (variant in listOf("clean", "degraded", "poor", "worse")) {
                val random = Random(7)
                var chars = 0.0
                var wordErrors = 0.0
                samples.forEachIndexed { n, texts ->
                    var page =
                        sheet {
                            var y = 120f
                            texts.forEach { y = paragraph(it, 100f, y, WIDTH - 200f, paint(n % 2 == 0)) }
                        }
                    if (variant == "degraded") page = degrade(page, random, 0.67f, 36f)
                    if (variant == "poor") page = degrade(page, random, 0.45f, 60f)
                    if (variant == "worse") page = degrade(page, random, 0.36f, 90f)
                    val result = read(save(page, "$variant-$n.png")).page
                    val (cer, wer) = rates(result.text, texts.joinToString(" "))
                    println("$TAG page variant=$variant n=$n cer=$cer wer=$wer confidence=${result.confidence} doubtful=${result.doubtful}")
                    // A page read this badly must never pass as reliable.
                    if (cer > 0.03) assertTrue("unflagged $variant page $n, confidence ${result.confidence}", result.doubtful)
                    chars += cer
                    wordErrors += wer
                }
                worst[variant] = chars / samples.size
                println("$TAG summary variant=$variant pages=${samples.size} cer=${chars / samples.size} wer=${wordErrors / samples.size}")
            }

            // Two columns: the error rate only stays low when the left one is read before the right one.
            val left = passages[1] + " " + passages[3]
            val right = passages[5] + " " + passages[7]
            val columns =
                sheet {
                    drawText("Notes on two topics set side by side for revision", 160f, 90f, paint(false))
                    paragraph(left, 80f, 170f, 500f, paint(true))
                    paragraph(right, 660f, 170f, 500f, paint(true))
                }
            val ordered = read(save(columns, "columns.png")).page.text
            val order = rates(ordered, "Notes on two topics set side by side for revision $left $right")
            println("$TAG columns cer=${order.first} wer=${order.second}")

            val rows =
                listOf(
                    listOf("Metal", "Symbol", "Density"),
                    listOf("Iron", "Fe", "7.9"),
                    listOf("Copper", "Cu", "8.9"),
                    listOf("Lead", "Pb", "11.3"),
                )
            val table =
                sheet {
                    rows.forEachIndexed { r, row ->
                        row.forEachIndexed { c, cell -> drawText(cell, 150f + c * 340f, 300f + r * 70f, paint(false)) }
                    }
                    drawText("density = mass ÷ volume", 150f, 760f, paint(false))
                    drawText("v = u + at", 150f, 840f, paint(false))
                }
            val found = read(save(table, "table.png"))
            val cells =
                found.blocks
                    .firstOrNull { it.type == BlockType.TABLE }
                    ?.text
                    .orEmpty()
            val expected = rows.flatten()
            val right2 = cells.split('\n', '\t').withIndex().count { (i, cell) -> expected.getOrNull(i).equals(cell, ignoreCase = true) }
            println("$TAG table cells=$right2/${expected.size} text=${cells.replace("\n", " / ").replace("\t", " | ")}")
            println("$TAG formulas=${found.blocks.filter { it.type == BlockType.FORMULA }.map { it.text }}")

            // A PDF holding only a picture goes through PDFBox, is found to be a scan and is rendered for reading.
            val scan = File(folder, "scan.pdf")
            val source = sheet { paragraph(passages[0], 100f, 200f, WIDTH - 200f, paint(true)) }
            PdfDocument().run {
                val page = startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                page.canvas.drawBitmap(source, null, RectF(0f, 0f, 595f, 842f), Paint(Paint.FILTER_BITMAP_FLAG))
                finishPage(page)
                scan.outputStream().use(::writeTo)
                close()
            }
            var parsed: ParsedPage? = null
            PdfBoxTextExtractor(context).extract(scan, 1) { _, _, page -> parsed = page }
            val fromPdf = reader.read("seed", DocumentType.PDF, listOf(scan), 1, requireNotNull(parsed)).page
            val pdfRates = rates(fromPdf.text, passages[0])
            println("$TAG scannedPdf pictures=${requireNotNull(parsed).pictures} source=${fromPdf.source} cer=${pdfRates.first}")

            println("$TAG time pages=$pages meanMs=${total / pages} slowestMs=$slowest pssKbGrowth=${Debug.getPss() - pssBefore}")
            reader.release()
            assertTrue("clean pages: ${worst["clean"]}", worst.getValue("clean") <= 0.05)
        }
}
