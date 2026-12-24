package com.gru.app.core.ingestion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.DocumentType
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

/** The longer side of a rendered PDF page: about 170 dpi on A4, enough for print without much memory. */
private const val RENDER_SIDE = 2000
private const val SKEW_SIDE = 800
private const val WORTH_TURNING = 0.3f
private const val PNG_QUALITY = 100
private const val CHANNELS = 3
private const val COLUMNS = 5

/** Draws one page for recognition: rendered or decoded, straightened, contrast stretched, saved as a temporary file. */
class AndroidPageImages(
    private val files: FileStore,
) : PageImages {
    override fun page(
        documentId: String,
        type: DocumentType,
        originals: List<File>,
        number: Int,
    ): ImageRef? =
        runCatching {
            val raw =
                if (type ==
                    DocumentType.PDF
                ) {
                    render(originals.first(), number)
                } else {
                    originals.getOrNull(number - 1)?.let { decodeImage(it) }
                }
            raw?.let { bitmap ->
                val (straight, turned) = prepare(bitmap)
                save(documentId, straight)?.copy(turned = turned)
            }
        }.getOrNull()

    override fun discard(image: ImageRef) {
        File(image.path).delete()
    }

    private fun render(
        file: File,
        number: Int,
    ): Bitmap =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                renderer.openPage(number - 1).use { page ->
                    val scale = RENDER_SIDE.toFloat() / maxOf(page.width, page.height)
                    val bitmap =
                        createBitmap(maxOf(1, (page.width * scale).toInt()), maxOf(1, (page.height * scale).toInt()))
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }

    private fun prepare(page: Bitmap): Pair<Bitmap, Float> {
        val shrink = minOf(1f, SKEW_SIDE.toFloat() / maxOf(page.width, page.height))
        val small =
            page.scale(maxOf(1, (page.width * shrink).toInt()), maxOf(1, (page.height * shrink).toInt()))
        val pixels = IntArray(small.width * small.height)
        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        val grey = IntArray(pixels.size) { (Color.red(pixels[it]) + Color.green(pixels[it]) + Color.blue(pixels[it])) / 3 }
        val angle = ImagePrep.skew(grey, small.width)
        val turn = if (abs(angle) < WORTH_TURNING) 0f else -angle

        // Turning grows the canvas so that no corner of the page is lost; the new area is white like paper.
        val matrix = Matrix().apply { postRotate(turn, page.width / 2f, page.height / 2f) }
        val bounds = android.graphics.RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()).also(matrix::mapRect)
        matrix.postTranslate(-bounds.left, -bounds.top)
        val out = createBitmap(bounds.width().toInt(), bounds.height().toInt())
        out.eraseColor(Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        ImagePrep.levels(grey)?.let { (black, white) -> paint.colorFilter = stretch(black, white) }
        Canvas(out).drawBitmap(page, matrix, paint)
        return out to turn
    }

    private fun stretch(
        black: Int,
        white: Int,
    ): ColorMatrixColorFilter {
        val gain = 255f / (white - black)
        val matrix = ColorMatrix().apply { setScale(gain, gain, gain, 1f) }
        val values = matrix.array
        // The fifth column of each colour row is the offset.
        for (row in 0 until CHANNELS) values[row * COLUMNS + COLUMNS - 1] = -black * gain
        return ColorMatrixColorFilter(values)
    }

    private fun save(
        documentId: String,
        page: Bitmap,
    ): ImageRef? {
        val bytes = ByteArrayOutputStream().also { page.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }.toByteArray()
        val written = files.write(StorageArea.DOCUMENTS, "$documentId/ocr-page.png", bytes.inputStream())
        return (written as? AppResult.Ok)?.let { ImageRef(it.value.file.path, page.width, page.height) }
    }
}
