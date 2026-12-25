package com.gru.app.core.model

import kotlin.math.ceil
import kotlin.math.hypot

/** Rubbing out, choosing and moving ink. Every function returns new lists; strokes that are not touched are kept. */
object InkEdit {
    // How far below a line a stroke may start and still belong to it, in sheet units; a dash has no height of its own.
    private const val SAME_LINE = 8f

    // How far apart the points of a stroke may be where it is rubbed, in sheet units.
    private const val FINEST = 4f

    // The fewest points that go round anything.
    private const val CORNERS = 3

    /** Without the strokes that come within [radius] of the eraser's path. */
    fun erase(
        strokes: List<InkStroke>,
        path: List<InkPoint>,
        radius: Float,
    ): List<InkStroke> = strokes.filterNot { touches(it, path, radius) }

    /** Rubs out only what is under the eraser; what is left of a stroke stays as shorter strokes. */
    fun rub(
        strokes: List<InkStroke>,
        path: List<InkPoint>,
        radius: Float,
    ): List<InkStroke> =
        strokes.flatMap { stroke ->
            if (!touches(stroke, path, radius)) return@flatMap listOf(stroke)
            val fine = stroke.copy(points = InkShape.filled(stroke.points, FINEST))
            val reach = radius + stroke.width / 2
            pieces(
                fine,
                fine.points.indices
                    .filter { InkShape.near(fine.points[it], path, reach) }
                    .toSet(),
            )
        }

    private fun pieces(
        stroke: InkStroke,
        gone: Set<Int>,
    ): List<InkStroke> {
        val left = mutableListOf<MutableList<InkPoint>>()
        stroke.points.forEachIndexed { i, point ->
            if (i in gone) return@forEachIndexed
            if (i == 0 || i - 1 in gone) left.add(mutableListOf())
            left.last().add(point)
        }
        return left.map { stroke.copy(points = it) }
    }

    /** Looks at the lines between the points too: a fast pen leaves them far apart. */
    private fun touches(
        stroke: InkStroke,
        path: List<InkPoint>,
        radius: Float,
    ): Boolean {
        val reach = radius + stroke.width / 2
        val line = stroke.points
        return line.any { InkShape.near(it, path, reach) } ||
            path.any { InkShape.near(it, line, reach) } ||
            line.zipWithNext().any { (a, b) -> path.zipWithNext().any { (c, d) -> InkShape.cross(a, b, c, d) } }
    }

    /**
     * [after] with every stroke that [before] had and it has not kept in its past. A stroke is known by when it was
     * begun, so only its first form is kept, not the pieces rubbing makes of it.
     */
    fun keeping(
        before: InkSheet,
        after: InkSheet,
    ): InkSheet {
        val kept = (before.past + after.past).distinct()
        val known = kept.mapTo(mutableSetOf()) { it.startedAt }
        val still = after.strokes.toHashSet()
        val gone = before.strokes.filter { it !in still && (it.startedAt == 0L || known.add(it.startedAt)) }
        return after.copy(past = (kept + gone).distinct())
    }

    /** Everything as it was first written, rubbed out or not. */
    fun original(sheet: InkSheet): InkSheet {
        val seen = mutableSetOf<Long>()
        val all = (sheet.past + sheet.strokes).filter { it.startedAt == 0L || seen.add(it.startedAt) }
        return InkSheet(all.sortedBy { it.startedAt }, sheet.height)
    }

    /** The strokes with most of their points inside the loop drawn round them. */
    fun inside(
        strokes: List<InkStroke>,
        loop: List<InkPoint>,
    ): Set<Int> {
        if (loop.size < CORNERS) return emptySet()
        return strokes.indices.filter { i -> strokes[i].points.count { within(it, loop) } * 2 > strokes[i].points.size }.toSet()
    }

    private fun within(
        p: InkPoint,
        loop: List<InkPoint>,
    ): Boolean {
        var odd = false
        var a = loop.last()
        loop.forEach { b ->
            if ((a.y > p.y) != (b.y > p.y) && p.x < a.x + (p.y - a.y) / (b.y - a.y) * (b.x - a.x)) odd = !odd
            a = b
        }
        return odd
    }

    /** [chosen] strokes shifted, never off the sheet's top or sides. */
    fun move(
        sheet: InkSheet,
        chosen: Set<Int>,
        dx: Float,
        dy: Float,
    ): InkSheet {
        val box = bounds(sheet.strokes.filterIndexed { i, _ -> i in chosen }) ?: return sheet
        val x = dx.coerceIn(minOf(-box.left, 0f), maxOf(InkSheet.WIDTH - box.right, 0f))
        val y = dy.coerceIn(minOf(-box.top, 0f), maxOf(sheet.height - box.bottom, 0f))
        return sheet.copy(
            strokes =
                sheet.strokes.mapIndexed { i, stroke ->
                    if (i !in chosen) stroke else stroke.copy(points = stroke.points.map { it.copy(x = it.x + x, y = it.y + y) })
                },
        )
    }

    /** The box round the strokes, in sheet units; null for none. */
    fun bounds(strokes: List<InkStroke>): PageBox? {
        val points = strokes.flatMap { it.points }
        if (points.isEmpty()) return null
        return PageBox(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    }

    /**
     * Strokes gathered into written lines, top to bottom: those whose heights overlap belong together. Groundwork for
     * reading handwriting (Stage 8).
     */
    fun lines(strokes: List<InkStroke>): List<Set<Int>> {
        val boxes = strokes.indices.mapNotNull { i -> bounds(listOf(strokes[i]))?.let { i to it } }.sortedBy { it.second.top }
        val lines = mutableListOf<MutableSet<Int>>()
        var bottom = -1f
        boxes.forEach { (i, box) ->
            val middle = (box.top + box.bottom) / 2
            if (middle > bottom + SAME_LINE) lines.add(mutableSetOf())
            lines.last().add(i)
            bottom = maxOf(bottom, box.bottom)
        }
        return lines
    }
}

/** Distances and crossings on the sheet. */
private object InkShape {
    /** Whether [point] is within [reach] of the line through [path]; a path of one point is a dot. */
    fun near(
        point: InkPoint,
        path: List<InkPoint>,
        reach: Float,
    ): Boolean = path.indices.any { distance(point, path[maxOf(it - 1, 0)], path[it]) <= reach }

    private fun distance(
        p: InkPoint,
        a: InkPoint,
        b: InkPoint,
    ): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val length = dx * dx + dy * dy
        val along = if (length == 0f) 0f else (((p.x - a.x) * dx + (p.y - a.y) * dy) / length).coerceIn(0f, 1f)
        return hypot(p.x - a.x - along * dx, p.y - a.y - along * dy)
    }

    /** Whether the lines a-b and c-d cross: the ends of each lie on different sides of the other. */
    fun cross(
        a: InkPoint,
        b: InkPoint,
        c: InkPoint,
        d: InkPoint,
    ): Boolean = side(a, b, c) * side(a, b, d) < 0 && side(c, d, a) * side(c, d, b) < 0

    private fun side(
        a: InkPoint,
        b: InkPoint,
        p: InkPoint,
    ): Float = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)

    /** The same line with points no more than [apart] from each other. */
    fun filled(
        points: List<InkPoint>,
        apart: Float,
    ): List<InkPoint> =
        points.take(1) +
            points.zipWithNext().flatMap { (a, b) ->
                val steps = maxOf(ceil(hypot(b.x - a.x, b.y - a.y) / apart).toInt(), 1)
                (1..steps).map { if (it == steps) b else between(a, b, it.toFloat() / steps) }
            }

    private fun between(
        a: InkPoint,
        b: InkPoint,
        part: Float,
    ) = InkPoint(
        a.x + (b.x - a.x) * part,
        a.y + (b.y - a.y) * part,
        a.pressure + (b.pressure - a.pressure) * part,
        a.tilt + (b.tilt - a.tilt) * part,
        a.time + ((b.time - a.time) * part).toInt(),
    )
}

/** Undo and redo of one sitting at a drawing. Sheets share their unchanged strokes, so keeping them is cheap. */
data class InkHistory(
    val now: InkSheet,
    private val before: List<InkSheet> = emptyList(),
    private val after: List<InkSheet> = emptyList(),
) {
    val canUndo get() = before.isNotEmpty()
    val canRedo get() = after.isNotEmpty()

    fun change(to: InkSheet): InkHistory = if (to == now) this else InkHistory(to, (before + now).takeLast(KEPT))

    fun undo(): InkHistory = if (canUndo) InkHistory(before.last(), before.dropLast(1), after + now) else this

    fun redo(): InkHistory = if (canRedo) InkHistory(after.last(), before + now, after.dropLast(1)) else this

    private companion object {
        const val KEPT = 200
    }
}

/** The drawing as an SVG file (plan T4.7.5). Pressure changes the width of a pen line from piece to piece. */
object InkSvg {
    private const val SEE_THROUGH = 0.4f

    fun write(sheet: InkSheet): String =
        buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${InkSheet.WIDTH} ${sheet.height}" """)
            append("""fill="none" stroke-linecap="round" stroke-linejoin="round">""")
            sheet.strokes.forEach { stroke(it) }
            append("</svg>")
        }

    private fun StringBuilder.stroke(stroke: InkStroke) {
        val colour = "#%06x".format(stroke.colour and 0xFFFFFF)
        if (stroke.tool == InkTool.HIGHLIGHTER) {
            path(stroke.points, colour, stroke.width, SEE_THROUGH)
        } else {
            InkPen.pieces(stroke).forEach { (from, to, width) -> path(listOf(from, to), colour, width, 1f) }
        }
    }

    private fun StringBuilder.path(
        points: List<InkPoint>,
        colour: String,
        width: Float,
        opacity: Float,
    ) {
        val start = points.firstOrNull() ?: return
        append("""<path stroke="$colour" stroke-width="$width" stroke-opacity="$opacity" d="M${start.x} ${start.y}""")
        points.forEach { append(" L${it.x} ${it.y}") }
        append("\"/>")
    }
}

/** How thick a pen line is along its way. */
object InkPen {
    private const val LIGHTEST = 0.35f

    /** The line as straight pieces with a width each; a dot is one piece that starts and ends in the same place. */
    fun pieces(stroke: InkStroke): List<Triple<InkPoint, InkPoint, Float>> {
        val points = if (stroke.points.size == 1) stroke.points + stroke.points else stroke.points
        return points.zipWithNext { a, b ->
            val pressure = ((a.pressure + b.pressure) / 2).coerceIn(0f, 1f)
            Triple(a, b, stroke.width * (LIGHTEST + (1 - LIGHTEST) * pressure))
        }
    }
}
