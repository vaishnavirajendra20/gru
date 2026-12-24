package com.gru.app.core.ingestion

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import java.io.Closeable
import java.io.File
import java.io.IOException

/**
 * The pages of a PDF as pictures, drawn by the platform. The renderer allows one open page at a time, so calls take
 * turns; call [render] off the main thread.
 */
class PdfPages private constructor(
    private val renderer: PdfRenderer,
) : Closeable {
    private var closed = false

    val count: Int = renderer.pageCount

    /** [index] starts at 0. Null after [close] or for a page that cannot be drawn. */
    @Synchronized
    fun render(
        index: Int,
        width: Int,
    ): Bitmap? {
        if (closed || index !in 0 until count || width <= 0) return null
        return renderer.openPage(index).use { page ->
            val height = (width.toLong() * page.height / page.width).toInt().coerceAtLeast(1)
            val bitmap = createBitmap(width, height)
            // Pages have no background of their own.
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    /** Height divided by width; null after [close] or for a page that cannot be opened. */
    @Synchronized
    fun shape(index: Int): Float? {
        if (closed || index !in 0 until count) return null
        return renderer.openPage(index).use { it.height.toFloat() / it.width }
    }

    /**
     * The part of page [index] starting at ([left], [top]) of the page drawn [pageWidth] pixels wide, so that a zoomed
     * page is sharp without ever holding the whole of it.
     */
    @Synchronized
    fun tile(
        index: Int,
        pageWidth: Int,
        left: Int,
        top: Int,
        side: Int,
    ): Bitmap? {
        val drawable = !closed && index in 0 until count
        if (!drawable || pageWidth <= 0 || side <= 0) return null
        return renderer.openPage(index).use { page ->
            val scale = pageWidth.toFloat() / page.width
            val width = minOf(side, pageWidth - left)
            val height = minOf(side, (page.height * scale).toInt() - top)
            if (width <= 0 || height <= 0) return null
            val bitmap = createBitmap(width, height)
            bitmap.eraseColor(Color.WHITE)
            val place = Matrix().apply { setScale(scale, scale) }
            place.postTranslate(-left.toFloat(), -top.toFloat())
            page.render(bitmap, null, place, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    @Synchronized
    override fun close() {
        if (!closed) renderer.close()
        closed = true
    }

    companion object {
        /** Null when the file is missing, damaged or password protected. */
        fun open(file: File): PdfPages? =
            try {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    PdfPages(PdfRenderer(descriptor))
                } catch (failure: IOException) {
                    descriptor.close()
                    throw failure
                }
            } catch (ignored: IOException) {
                null
            } catch (ignored: SecurityException) {
                null
            }
    }
}
