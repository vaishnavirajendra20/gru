package com.gru.app.feature.diagram

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.core.graphics.createBitmap
import com.gru.app.core.diagram.Box
import com.gru.app.core.model.Diagram
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.min

private const val MARGIN = 32f
private const val SHARP = 2f
private const val LARGEST_SIDE = 4096f
private const val PNG_QUALITY = 100

/** The space the boxes take up: left, top, width, height, with a margin. */
internal fun bounds(boxes: List<Box>): FloatArray {
    if (boxes.isEmpty()) return floatArrayOf(0f, 0f, MARGIN, MARGIN)
    val left = boxes.minOf { it.center.x - it.width / 2 } - MARGIN
    val top = boxes.minOf { it.center.y - it.height / 2 } - MARGIN
    val right = boxes.maxOf { it.center.x + it.width / 2 } + MARGIN
    val bottom = boxes.maxOf { it.center.y + it.height / 2 } + MARGIN
    return floatArrayOf(left, top, right - left, bottom - top)
}

/** The whole diagram as a picture, made smaller if it is very large. */
internal fun picture(
    painter: Painter,
    background: Int,
    diagram: Diagram,
    boxes: List<Box>,
): Bitmap {
    val (left, top, width, height) = bounds(boxes)
    val scale = min(SHARP, LARGEST_SIDE / maxOf(width, height))
    val bitmap = createBitmap(ceil(width * scale).toInt(), ceil(height * scale).toInt())
    val canvas = Canvas(bitmap)
    canvas.drawColor(background)
    canvas.scale(scale, scale)
    canvas.translate(-left, -top)
    painter.draw(canvas, diagram, boxes)
    return bitmap
}

private const val SMALL_SIDE = 480f

/** A small picture of the whole diagram, for a list of them. */
internal fun thumbnail(
    painter: Painter,
    background: Int,
    diagram: Diagram,
    boxes: List<Box>,
): Bitmap {
    val (left, top, width, height) = bounds(boxes)
    val scale = min(1f, SMALL_SIDE / maxOf(width, height))
    val bitmap = createBitmap(ceil(width * scale).toInt().coerceAtLeast(1), ceil(height * scale).toInt().coerceAtLeast(1))
    val canvas = Canvas(bitmap)
    canvas.drawColor(background)
    canvas.scale(scale, scale)
    canvas.translate(-left, -top)
    painter.draw(canvas, diagram, boxes)
    return bitmap
}

internal fun writePng(
    bitmap: Bitmap,
    out: OutputStream,
) = bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)

/** One page the size of the diagram. */
internal fun writePdf(
    painter: Painter,
    diagram: Diagram,
    boxes: List<Box>,
    out: OutputStream,
) {
    val (left, top, width, height) = bounds(boxes)
    val pdf = PdfDocument()
    try {
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(ceil(width).toInt(), ceil(height).toInt(), 1).create())
        page.canvas.translate(-left, -top)
        painter.draw(page.canvas, diagram, boxes)
        pdf.finishPage(page)
        pdf.writeTo(out)
    } finally {
        pdf.close()
    }
}
