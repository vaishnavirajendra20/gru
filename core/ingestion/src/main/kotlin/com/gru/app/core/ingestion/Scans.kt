package com.gru.app.core.ingestion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.gru.app.core.common.AppResult
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import java.io.ByteArrayOutputStream
import java.io.File

/** Scanned pages wait here, under the documents, until their import has copied them. */
internal const val INCOMING = "incoming"
private const val DETECT_SIDE = 240
private const val MAX_SIDE = 2400
private const val QUALITY = 90
private const val STALE_MILLIS = 24L * 60 * 60 * 1000

/** Camera pages on their way into the library: find the paper, straighten it, keep it until it is imported. */
class Scans(
    private val files: FileStore,
) {
    /** The picture as it will be shown and cut; null when it cannot be read. */
    fun load(photo: File): Bitmap? = decodeImage(photo, MAX_SIDE)

    fun detect(photo: Bitmap): Quad {
        val longest = maxOf(photo.width, photo.height)
        val small = photo.scale(maxOf(2, photo.width * DETECT_SIDE / longest), maxOf(2, photo.height * DETECT_SIDE / longest))
        val pixels = IntArray(small.width * small.height)
        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        val light =
            IntArray(pixels.size) { (Color.red(pixels[it]) + Color.green(pixels[it]) + Color.blue(pixels[it])) / 3 }
        return PageDetector.detect(light, small.width, small.height)
    }

    /** Saves the part of [photo] inside [quad] as an upright rectangle. [name] has no folder. */
    fun save(
        photo: Bitmap,
        quad: Quad,
        name: String,
    ): File? {
        val (width, height) = quad.size(photo.width, photo.height)
        val from = quad.corners.flatMap { listOf(it.x * photo.width, it.y * photo.height) }.toFloatArray()
        val to = floatArrayOf(0f, 0f, width.toFloat(), 0f, width.toFloat(), height.toFloat(), 0f, height.toFloat())
        val matrix = Matrix().apply { setPolyToPoly(from, 0, to, 0, quad.corners.size) }
        val page = createBitmap(width, height)
        Canvas(page).drawBitmap(photo, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        val out = ByteArrayOutputStream()
        page.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        val written = files.write(StorageArea.DOCUMENTS, "$INCOMING/$name.jpg", out.toByteArray().inputStream())
        return (written as? AppResult.Ok)?.value?.file
    }

    /** Removes pages of scans that were abandoned long ago; those named in [waiting] are still to be imported. */
    fun sweep(
        now: Long,
        waiting: Set<String> = emptySet(),
    ) {
        val folder = files.resolve(StorageArea.DOCUMENTS, INCOMING)
        folder
            .listFiles()
            .orEmpty()
            .filter { now - it.lastModified() > STALE_MILLIS && it.name !in waiting }
            .forEach { it.delete() }
    }
}
