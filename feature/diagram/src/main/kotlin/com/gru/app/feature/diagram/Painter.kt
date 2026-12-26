package com.gru.app.feature.diagram

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.withTranslation
import com.gru.app.core.diagram.Box
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.NodeType
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val TEXT = 14f
private const val SMALL = 12f
private const val CORNER = 12f
private const val LINE = 2f
private const val PICKED = 4f
private const val INSET = 8f
private const val HEAD = 10f
private const val HEAD_ANGLE = 0.45
private const val LOWEST_LINE = 4

/** The colours a diagram is drawn in, as Android colour numbers. */
data class Palette(
    val background: Int,
    val box: Int,
    val strong: Int,
    val text: Int,
    val line: Int,
    val accent: Int,
)

/** Draws a diagram on any Android canvas, so the screen, the picture and the PDF are the same. */
class Painter(
    private val palette: Palette,
    private val words: (DiagramEdge) -> String,
) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)

    fun draw(
        canvas: Canvas,
        diagram: Diagram,
        boxes: List<Box>,
        picked: String? = null,
    ) {
        val at = boxes.associateBy { it.node.id }
        diagram.edges.forEach { edge ->
            val from = at[edge.from] ?: return@forEach
            val to = at[edge.to] ?: return@forEach
            link(canvas, edge, from, to)
        }
        boxes.forEach { box(canvas, it, it.node.id == picked) }
    }

    private fun link(
        canvas: Canvas,
        edge: DiagramEdge,
        from: Box,
        to: Box,
    ) {
        val start = edgeOf(from, to.center.x, to.center.y)
        val end = edgeOf(to, from.center.x, from.center.y)
        stroke.color = palette.line
        stroke.strokeWidth = LINE
        canvas.drawLine(start.first, start.second, end.first, end.second, stroke)
        if (edge.directed) head(canvas, start, end)
        label(canvas, words(edge), (start.first + end.first) / 2, (start.second + end.second) / 2)
    }

    /** Where the line from a box's centre towards a point leaves the box. */
    private fun edgeOf(
        box: Box,
        x: Float,
        y: Float,
    ): Pair<Float, Float> {
        val dx = x - box.center.x
        val dy = y - box.center.y
        if (dx == 0f && dy == 0f) return box.center.x to box.center.y
        val scale = minOf(box.width / 2 / abs(dx).coerceAtLeast(1f), box.height / 2 / abs(dy).coerceAtLeast(1f))
        return box.center.x + dx * scale to box.center.y + dy * scale
    }

    private fun head(
        canvas: Canvas,
        start: Pair<Float, Float>,
        end: Pair<Float, Float>,
    ) {
        val angle = atan2((end.second - start.second).toDouble(), (end.first - start.first).toDouble())
        val path = Path()
        path.moveTo(end.first, end.second)
        listOf(angle - HEAD_ANGLE, angle + HEAD_ANGLE).forEach {
            path.lineTo(end.first - (HEAD * cos(it)).toFloat(), end.second - (HEAD * sin(it)).toFloat())
        }
        path.close()
        fill.color = palette.line
        canvas.drawPath(path, fill)
    }

    private fun label(
        canvas: Canvas,
        words: String,
        x: Float,
        y: Float,
    ) {
        if (words.isEmpty()) return
        text.textSize = SMALL
        val width = text.measureText(words)
        fill.color = palette.background
        canvas.drawRect(x - width / 2 - 2, y - SMALL / 2 - 2, x + width / 2 + 2, y + SMALL / 2 + 2, fill)
        text.color = palette.text
        canvas.drawText(words, x - width / 2, y + SMALL / 2 - 2, text)
    }

    private fun box(
        canvas: Canvas,
        box: Box,
        picked: Boolean,
    ) {
        val area =
            RectF(
                box.center.x - box.width / 2,
                box.center.y - box.height / 2,
                box.center.x + box.width / 2,
                box.center.y + box.height / 2,
            )
        fill.color = if (box.node.type == NodeType.TOPIC) palette.strong else palette.box
        stroke.color = if (picked) palette.accent else palette.line
        stroke.strokeWidth = if (picked) PICKED else LINE
        canvas.drawRoundRect(area, CORNER, CORNER, fill)
        canvas.drawRoundRect(area, CORNER, CORNER, stroke)
        words(canvas, box.node.label, box)
    }

    private fun words(
        canvas: Canvas,
        label: String,
        box: Box,
    ) {
        text.textSize = TEXT
        text.color = palette.text
        val width = (box.width - 2 * INSET).toInt()
        val lines = ((box.height - INSET) / (TEXT * 1.4f)).toInt().coerceAtLeast(1)
        val layout =
            StaticLayout.Builder
                .obtain(label, 0, label.length, text, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(lines.coerceAtLeast(LOWEST_LINE.coerceAtMost(lines)))
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        canvas.withTranslation(box.center.x - width / 2f, box.center.y - layout.height / 2f) { layout.draw(this) }
    }
}
