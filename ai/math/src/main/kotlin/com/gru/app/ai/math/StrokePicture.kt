package com.gru.app.ai.math

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import com.gru.app.core.aiapi.Stroke

// The margin round the writing and the share of the height the writing itself takes.
private const val MARGIN = 0.2f
private const val WRITING = 0.8f

/**
 * The same drawing as :ai:ink makes, as the reader was measured with it (`tools/hw_bench.py`):
 * black on white, [height] pixels high, the line
 * [pen] of that height wide, never wider than [widest].
 */
internal fun picture(
    strokes: List<Stroke>,
    height: Int,
    pen: Float,
    widest: Int,
): Bitmap {
    val points = strokes.flatMap { it.points }
    val left = points.minOf { it.x }
    val top = points.minOf { it.y }
    val wide = maxOf(points.maxOf { it.x } - left, 1f)
    val high = maxOf(points.maxOf { it.y } - top, 1f)
    val margin = height * MARGIN
    val scale = minOf(height * WRITING / high, (widest - 2 * margin) / wide)
    val bitmap = createBitmap((wide * scale + 2 * margin).toInt().coerceIn(height, widest), height)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = maxOf(height * pen, 1f)
        }
    strokes.filter { it.points.isNotEmpty() }.forEach { stroke ->
        val path = Path()
        stroke.points.forEachIndexed { i, point ->
            val x = (point.x - left) * scale + margin
            val y = (point.y - top) * scale + margin
            if (i == 0) path.moveTo(x, y)
            path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }
    return bitmap
}
