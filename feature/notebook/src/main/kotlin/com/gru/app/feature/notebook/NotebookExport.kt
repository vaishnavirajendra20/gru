package com.gru.app.feature.notebook

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.InkFile
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkSvg
import com.gru.app.core.model.Latex
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.Notebook
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// A4 in points.
private const val WIDTH = 595
private const val HEIGHT = 842
private const val MARGIN = 48f
private const val TEXT = 11f
private const val HEADING = 16f
private const val GAP = 12f
private const val LARGEST_PICTURE = 1600

/** One page of a notebook with what is on it, and the words that say where each block came from. */
data class ExportPage(
    val page: NotePage,
    val blocks: List<NoteBlock>,
    /** For each block that has one: the label of where it came from. */
    val sources: Map<String, String> = emptyMap(),
)

/** Copies a notebook out (plan T4.6.4): a PDF to read or print, or its data and pictures as a zip. Calls block. */
class NotebookExport(
    private val picture: (String) -> File,
) {
    /** [labels] are the headings given to copied and AI-written blocks, so that they are never taken for the student's. */
    fun pdf(
        pages: List<ExportPage>,
        labels: Map<BlockKind, String>,
        out: OutputStream,
    ) {
        val pdf = PdfDocument()
        try {
            val sheet = Sheet(pdf)
            pages.forEach { entry ->
                sheet.turn()
                if (entry.page.title.isNotBlank()) sheet.text(entry.page.title, HEADING)
                entry.blocks.forEach { block ->
                    labels[block.kind]?.let { sheet.text(it, TEXT, bold = true) }
                    block.image?.let { put(sheet, block.kind, picture(it)) }
                    if (block.text.isNotEmpty()) sheet.text(Latex.readable(block.text), TEXT)
                    entry.sources[block.id]?.let { sheet.text(it, TEXT) }
                    sheet.space()
                }
            }
            sheet.finish()
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }

    private fun put(
        sheet: Sheet,
        kind: BlockKind,
        file: File,
    ) {
        if (kind == BlockKind.INK) {
            ink(file)?.let(sheet::drawing)
        } else {
            decode(file, LARGEST_PICTURE)?.let(sheet::picture)
        }
    }

    fun data(
        notebook: Notebook,
        pages: List<ExportPage>,
        out: OutputStream,
    ) {
        ZipOutputStream(out).use { zip ->
            val written =
                pages.map { entry ->
                    val blocks =
                        entry.blocks.map { block ->
                            block.image?.let { name ->
                                val file = picture(name)
                                if (file.isFile) {
                                    zip.putNextEntry(ZipEntry(held(block)))
                                    file.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                                if (block.kind == BlockKind.INK) {
                                    ink(file)?.let { sheet ->
                                        zip.putNextEntry(ZipEntry("${held(block)}.svg"))
                                        zip.write(InkSvg.write(sheet).toByteArray())
                                        zip.closeEntry()
                                    }
                                }
                            }
                            JSONObject()
                                .put("kind", block.kind.name)
                                .put("text", block.text)
                                .putOpt(if (block.kind == BlockKind.INK) "drawing" else "picture", block.image?.let { held(block) })
                                .putOpt("source", entry.sources[block.id])
                        }
                    JSONObject()
                        .put("title", entry.page.title)
                        .put("template", entry.page.template.name)
                        .put("blocks", JSONArray(blocks))
                }
            zip.putNextEntry(ZipEntry("notebook.json"))
            zip.write(
                JSONObject()
                    .put("name", notebook.name)
                    .put("pages", JSONArray(written))
                    .toString()
                    .toByteArray(),
            )
            zip.closeEntry()
        }
    }
}

/** Where a block's file is in the zip. */
private fun held(block: NoteBlock) = if (block.kind == BlockKind.INK) "drawings/${block.id}" else "pictures/${block.id}"

private fun ink(file: File): InkSheet? =
    try {
        file.inputStream().use(InkFile::read)
    } catch (ignored: IOException) {
        null
    }

/** Puts things down the sheets of a PDF, starting another when one is full. */
private class Sheet(
    private val pdf: PdfDocument,
) {
    private var page: PdfDocument.Page? = null
    private var number = 0
    private var y = MARGIN

    fun turn() {
        finish()
        page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, ++number).create())
        y = MARGIN
    }

    fun finish() {
        page?.let(pdf::finishPage)
        page = null
    }

    fun space() {
        y += GAP
    }

    fun text(
        words: String,
        size: Float,
        bold: Boolean = false,
    ) {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                isFakeBoldText = bold
            }
        val layout =
            StaticLayout.Builder
                .obtain(words, 0, words.length, paint, (WIDTH - 2 * MARGIN).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
        // Line by line, so that a long note carries over to the next sheet.
        for (line in 0 until layout.lineCount) {
            val height = layout.getLineBottom(line) - layout.getLineTop(line)
            if (y + height > HEIGHT - MARGIN) turn()
            canvas().withTranslation(MARGIN, y - layout.getLineTop(line)) {
                clipRect(0, layout.getLineTop(line), layout.width, layout.getLineBottom(line))
                layout.draw(this)
            }
            y += height
        }
    }

    /** As lines, not as a picture, and over as many sheets as it needs. */
    fun drawing(ink: InkSheet) {
        val scale = (WIDTH - 2 * MARGIN) / InkSheet.WIDTH
        val height = usedHeight(ink) * scale
        var done = 0f
        while (done < height) {
            val room = HEIGHT - MARGIN - y
            // A drawing that fits on a fresh sheet is not cut in two.
            if (room < minOf(height - done, HEIGHT - 2 * MARGIN)) {
                turn()
                continue
            }
            val part = minOf(room, height - done)
            canvas().withTranslation(MARGIN, y - done) {
                clipRect(0f, done, WIDTH - 2 * MARGIN, done + part)
                scale(scale, scale)
                drawInk(ink.strokes)
            }
            y += part
            done += part
        }
    }

    fun picture(bitmap: Bitmap) {
        val scale = minOf(1f, (WIDTH - 2 * MARGIN) / bitmap.width, (HEIGHT - 2 * MARGIN) / bitmap.height)
        val width = bitmap.width * scale
        val height = bitmap.height * scale
        if (y + height > HEIGHT - MARGIN) turn()
        canvas().drawBitmap(bitmap, null, RectF(MARGIN, y, MARGIN + width, y + height), null)
        y += height
    }

    private fun canvas(): Canvas = checkNotNull(page).canvas
}

/** The picture at no more than about [largest] pixels on its long side; null if it cannot be read. */
internal fun decode(
    file: File,
    largest: Int,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0) return null
    val options = BitmapFactory.Options()
    options.inSampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > largest) options.inSampleSize *= 2
    return BitmapFactory.decodeFile(file.path, options)
}
