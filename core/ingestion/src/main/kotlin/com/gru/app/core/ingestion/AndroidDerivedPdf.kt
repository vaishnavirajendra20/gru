package com.gru.app.core.ingestion

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.gru.app.core.model.AppError
import com.gru.app.core.model.DocumentType
import java.io.File
import java.io.OutputStream

/** A4 in points. */
private const val WIDTH = 595
private const val HEIGHT = 842
private const val MARGIN = 48
private const val TEXT_SIZE = 12f
private val HEADING = Regex("(?m)^#{1,6} ")

/** The longer side a picture is decoded at: sharp enough for OCR, small enough for memory. */
private const val MAX_IMAGE_SIDE = 2000

class AndroidDerivedPdf : DerivedPdf {
    override fun write(
        type: DocumentType,
        originals: List<File>,
        pages: List<String>,
        out: OutputStream,
    ) {
        val pdf = PdfDocument()
        try {
            if (type == DocumentType.IMAGE) {
                originals.forEachIndexed { i, file -> picture(pdf, i + 1, file) }
            } else {
                // The "# " the Word parser puts before headings for the chunker is not part of the document.
                pages.forEachIndexed { i, text -> text(pdf, i + 1, if (type == DocumentType.DOCX) text.replace(HEADING, "") else text) }
            }
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }

    /** A page grows taller rather than losing lines, so page numbers stay those of the text. */
    private fun text(
        pdf: PdfDocument,
        number: Int,
        text: String,
    ) {
        val paint =
            TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = TEXT_SIZE
                isLinearText = true
            }
        val layout =
            StaticLayout.Builder
                .obtain(text, 0, text.length, paint, WIDTH - 2 * MARGIN)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
        val height = maxOf(HEIGHT, layout.height + 2 * MARGIN)
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH, height, number).create())
        page.canvas.translate(MARGIN.toFloat(), MARGIN.toFloat())
        layout.draw(page.canvas)
        pdf.finishPage(page)
    }

    private fun picture(
        pdf: PdfDocument,
        number: Int,
        file: File,
    ) {
        val bitmap = decodeImage(file) ?: throw Unreadable(AppError.ParseFailed)
        val height = WIDTH * bitmap.height / bitmap.width
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH, maxOf(1, height), number).create())
        page.canvas.drawBitmap(bitmap, null, Rect(0, 0, WIDTH, height), null)
        pdf.finishPage(page)
    }
}

/** A picture no larger than [MAX_IMAGE_SIDE], turned the way the camera held it (from Android 9 on). */
internal fun decodeImage(
    file: File,
    maxSide: Int = MAX_IMAGE_SIDE,
): Bitmap? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                if (longest > maxSide) {
                    decoder.setTargetSize(info.size.width * maxSide / longest, info.size.height * maxSide / longest)
                }
            }
        }.getOrNull()
    } else {
        decodeOld(file, maxSide)
    }

private fun decodeOld(
    file: File,
    maxSide: Int,
): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    options.inSampleSize = 1
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > maxSide) options.inSampleSize *= 2
    options.inJustDecodeBounds = false
    return BitmapFactory.decodeFile(file.path, options)
}
