package com.gru.app.feature.notebook

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import com.gru.app.core.model.InkEdit
import com.gru.app.core.model.InkPen
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import kotlin.math.sqrt

private const val SEE_THROUGH = 102
private const val BELOW_INK = 40f
private const val SHORTEST_SHOWN = 300f

private const val MOST_PIXELS = 8_000_000f

/** Draws strokes in sheet units: the one drawing code for the screen, the PDF and the picture. */
internal fun Canvas.drawInk(strokes: List<InkStroke>) {
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    strokes.forEach { stroke ->
        paint.color = stroke.colour
        if (stroke.tool == InkTool.HIGHLIGHTER) {
            paint.alpha = SEE_THROUGH
            paint.strokeWidth = stroke.width
            drawPath(path(stroke), paint)
        } else {
            InkPen.pieces(stroke).forEach { (from, to, width) ->
                paint.strokeWidth = width
                if (from == to) drawPoint(from.x, from.y, paint) else drawLine(from.x, from.y, to.x, to.y, paint)
            }
        }
    }
}

private fun path(stroke: InkStroke) =
    Path().apply {
        stroke.points.firstOrNull()?.let { moveTo(it.x, it.y) }
        stroke.points.forEach { lineTo(it.x, it.y) }
    }

/** How much of the sheet has anything on it, for showing and printing without the empty paper below. */
internal fun usedHeight(sheet: InkSheet): Float {
    val bottom = InkEdit.bounds(sheet.strokes)?.bottom ?: 0f
    return (bottom + BELOW_INK).coerceIn(SHORTEST_SHOWN, sheet.height)
}

/** The whole sheet as a picture, on white, [width] pixels wide. */
internal fun inkPicture(
    sheet: InkSheet,
    width: Int,
): Bitmap {
    // A very tall sheet is drawn smaller, or the picture would not fit in memory.
    val fits = sqrt(MOST_PIXELS * InkSheet.WIDTH / sheet.height).toInt()
    val wide = minOf(width, fits)
    val scale = wide / InkSheet.WIDTH
    val bitmap = createBitmap(wide, (sheet.height * scale).toInt())
    Canvas(bitmap).apply {
        drawColor(Color.WHITE)
        scale(scale, scale)
        drawInk(sheet.strokes)
    }
    return bitmap
}
