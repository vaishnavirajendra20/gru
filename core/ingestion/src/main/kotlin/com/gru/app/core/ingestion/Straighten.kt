package com.gru.app.core.ingestion

import com.gru.app.core.model.PageBox
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Recognition reads a straightened copy of a page, which is larger than the page itself. This puts a box found on that
 * copy back on the page as printed.
 */
object Straighten {
    /** [box] is in fractions of the [width] by [height] copy, which is the page turned [degrees] clockwise. */
    fun undo(
        box: PageBox,
        width: Int,
        height: Int,
        degrees: Float,
    ): PageBox {
        if (degrees == 0f) return box
        val angle = Math.toRadians(degrees.toDouble())
        val c = cos(angle)
        val s = sin(angle)
        val divisor = c * c - s * s
        val pageWidth = (width * c - height * abs(s)) / divisor
        val pageHeight = (height * c - width * abs(s)) / divisor
        val x = ((box.left + box.right) / 2 - HALF) * width
        val y = ((box.top + box.bottom) / 2 - HALF) * height
        val middleX = (x * c + y * s) / pageWidth + HALF
        val middleY = (y * c - x * s) / pageHeight + HALF
        val halfWide = (box.right - box.left) * width / pageWidth / 2
        val halfHigh = (box.bottom - box.top) * height / pageHeight / 2
        return PageBox(
            (middleX - halfWide).toFloat().coerceIn(0f, 1f),
            (middleY - halfHigh).toFloat().coerceIn(0f, 1f),
            (middleX + halfWide).toFloat().coerceIn(0f, 1f),
            (middleY + halfHigh).toFloat().coerceIn(0f, 1f),
        )
    }

    private const val HALF = 0.5f
}
