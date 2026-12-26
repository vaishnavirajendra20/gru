package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.NodeType
import com.gru.app.core.model.Point
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

const val BOX_WIDTH = 180f
private const val LINE_HEIGHT = 20f
private const val PADDING = 24f
private const val LETTERS_A_LINE = 20
private const val MOST_LINES = 4
private const val TABLE_LINES = 6
private const val ACROSS = 40f
private const val DOWN = 56f
private const val RING = 240f
private const val TAU = 2 * PI
private const val PASSES = 4

/** A node where it is drawn: [center] and its size, in the diagram's own units (dp at no zoom). */
data class Box(
    val node: DiagramNode,
    val center: Point,
    val width: Float,
    val height: Float,
)

/** How tall a box must be for its label, wrapped. */
fun boxHeight(node: DiagramNode): Float {
    var lines = 1
    var used = 0
    node.label.split(' ').forEach { word ->
        if (used > 0 && used + 1 + word.length > LETTERS_A_LINE) {
            lines++
            used = word.length
        } else {
            used += word.length + if (used > 0) 1 else 0
        }
    }
    val most = if (node.type == NodeType.ATTRIBUTE || node.type == NodeType.STEP) TABLE_LINES else MOST_LINES
    return lines.coerceAtMost(most) * LINE_HEIGHT + PADDING
}

/** The nodes that show: everything under a collapsed node is hidden, unless another open path reaches it. */
fun visible(diagram: Diagram): Set<String> {
    val closed =
        diagram.nodes
            .filter { it.collapsed }
            .map { it.id }
            .toSet()
    val all = diagram.nodes.map { it.id }.toSet()
    if (closed.isEmpty()) return all
    val next = diagram.edges.groupBy({ it.from }, { it.to })
    val into = diagram.edges.map { it.to }.toSet()
    val queue = ArrayDeque(all.filter { it !in into }.ifEmpty { listOfNotNull(diagram.nodes.firstOrNull()?.id) })
    val seen = queue.toMutableSet()
    while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        if (id !in closed) next[id].orEmpty().filter(seen::add).forEach(queue::add)
    }
    // Parts of the diagram that nothing reaches from a start (a ring of links) stay on show.
    val below = mutableSetOf<String>()
    val under = ArrayDeque(closed)
    while (under.isNotEmpty()) next[under.removeFirst()].orEmpty().filter(below::add).forEach(under::add)
    return seen + (all - below)
}

/**
 * Places every visible node (plan T9.3.2): a mind map as rings round its centre, a comparison as two columns, the
 * rest in layers from top to bottom. The same diagram always comes out the same. A node the student moved stays put.
 */
fun layout(diagram: Diagram): List<Box> {
    val shown = visible(diagram)
    val nodes = diagram.nodes.filter { it.id in shown }
    val seen =
        diagram.copy(nodes = nodes, edges = diagram.edges.filter { it.from in shown && it.to in shown })
    val places =
        when (diagram.type) {
            DiagramType.MIND_MAP -> rings(seen)
            DiagramType.COMPARISON -> columns(seen)
            else -> packed(seen)
        }
    return nodes.map { Box(it, it.at ?: places.getValue(it.id), BOX_WIDTH, boxHeight(it)) }
}

private fun rings(diagram: Diagram): Map<String, Point> {
    val children = diagram.edges.groupBy({ it.from }, { it.to })
    val into = diagram.edges.map { it.to }.toSet()
    val roots = diagram.nodes.map { it.id }.filter { it !in into }
    val places = mutableMapOf<String, Point>()
    val leaves = mutableMapOf<String, Int>()

    fun count(
        id: String,
        path: Set<String>,
    ): Int {
        val under = children[id].orEmpty().filter { it !in path }
        return (if (under.isEmpty()) 1 else under.sumOf { count(it, path + id) }).also { leaves[id] = it }
    }
    val total = roots.sumOf { count(it, emptySet()) }.coerceAtLeast(1)
    // The outer ring is made large enough that neighbouring leaves do not touch.
    val spread = max(RING, (total * (BOX_WIDTH + ACROSS) / TAU).toFloat() / 2)

    fun place(
        id: String,
        depth: Int,
        from: Double,
        to: Double,
    ) {
        if (id in places) return
        val angle = (from + to) / 2
        val radius = if (depth == 0) 0f else RING + (depth - 1) * spread
        places[id] = Point((radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat())
        var start = from
        val under = children[id].orEmpty()
        val sum = under.sumOf { leaves[it] ?: 1 }.coerceAtLeast(1)
        under.forEach { child ->
            val span = (to - from) * (leaves[child] ?: 1) / sum
            place(child, depth + 1, start, start + span)
            start += span
        }
    }
    var start = 0.0
    roots.forEach {
        val span = TAU * (leaves[it] ?: 1) / total
        place(it, if (roots.size == 1) 0 else 1, start, start + span)
        start += span
    }
    var spare = 0
    diagram.nodes.filter { it.id !in places }.forEach { places[it.id] = Point(spare++ * (BOX_WIDTH + ACROSS), 0f) }
    return apart(diagram.nodes, places)
}

/** Pushes overlapping boxes away from each other, the outer one further out, until none touch. */
private fun apart(
    nodes: List<DiagramNode>,
    places: Map<String, Point>,
): Map<String, Point> {
    val out = places.toMutableMap()
    val placed = mutableListOf<DiagramNode>()
    nodes.sortedBy { out.getValue(it.id).let { p -> p.x * p.x + p.y * p.y } }.forEach { node ->
        var at = out.getValue(node.id)

        fun hits() =
            placed.any { other ->
                val there = out.getValue(other.id)
                abs(there.x - at.x) < BOX_WIDTH + PADDING / 2 &&
                    abs(there.y - at.y) < (boxHeight(node) + boxHeight(other)) / 2 + PADDING / 2
            }
        var step = 0
        val start = at
        while (hits()) {
            step++
            val length = kotlin.math.hypot(start.x, start.y).coerceAtLeast(1f)
            at = Point(start.x + start.x / length * step * PADDING, start.y + start.y / length * step * PADDING + 1f * step)
        }
        out[node.id] = at
        placed += node
    }
    return out
}

private fun columns(diagram: Diagram): Map<String, Point> {
    val sides = diagram.nodes.filter { it.type != NodeType.ATTRIBUTE }
    val places = mutableMapOf<String, Point>()
    val width = BOX_WIDTH * 2
    sides.forEachIndexed { index, side ->
        val x = index * (width + ACROSS)
        places[side.id] = Point(x, 0f)
        var y = boxHeight(side) / 2 + DOWN
        diagram.edges.filter { it.from == side.id }.mapNotNull { edge -> diagram.nodes.find { it.id == edge.to } }.forEach {
            if (it.type == NodeType.ATTRIBUTE) {
                places[it.id] = Point(x, y + boxHeight(it) / 2)
                y += boxHeight(it) + ACROSS / 2
            }
        }
    }
    var spare = 0
    diagram.nodes.filter { it.id !in places }.forEach {
        places[it.id] = Point(sides.size * (width + ACROSS), spare++ * (DOWN * 2))
    }
    return places
}

/** The links that do not close a ring, so that layers can be counted. */
private fun forward(diagram: Diagram): List<Pair<String, String>> {
    val next = diagram.edges.groupBy({ it.from }, { it.to })
    val done = mutableSetOf<String>()
    val open = mutableSetOf<String>()
    val kept = mutableListOf<Pair<String, String>>()

    fun visit(id: String) {
        open += id
        next[id].orEmpty().forEach { to ->
            if (to !in open) {
                kept += id to to
                if (to !in done) visit(to)
            }
        }
        open -= id
        done += id
    }
    diagram.nodes.forEach { if (it.id !in done) visit(it.id) }
    return kept
}

/**
 * Each group of linked nodes is laid out by itself and the groups are set side by side, so that no line of one runs
 * behind the boxes of another.
 */
private fun packed(diagram: Diagram): Map<String, Point> {
    val groups = groups(diagram).map { layers(it) to it }
    val places = mutableMapOf<String, Point>()
    // About as wide as it is tall, so that "fit" leaves the words as large as it can.
    val area = groups.sumOf { (it, _) -> (span(it, true) + DOWN).toDouble() * (span(it, false) + DOWN) }
    val widest = max(groups.maxOfOrNull { (it, _) -> span(it, true) } ?: 0f, kotlin.math.sqrt(area).toFloat())
    var x = 0f
    var y = 0f
    var tallest = 0f
    groups.forEach { (group, part) ->
        val width = span(group, true)
        if (x > 0 && x + width > widest) {
            x = 0f
            y += tallest + DOWN
            tallest = 0f
        }
        val left = group.values.minOf { it.x }
        val top = part.nodes.minOf { group.getValue(it.id).y - boxHeight(it) / 2 }
        group.forEach { (id, at) -> places[id] = Point(at.x - left + x, at.y - top + y) }
        x += width + ACROSS
        tallest = max(tallest, span(group, false))
    }
    return places
}

/** The room a laid-out group takes, across or down. */
private fun span(
    group: Map<String, Point>,
    across: Boolean,
): Float {
    val values = group.values.map { if (across) it.x else it.y }
    return values.max() - values.min() + if (across) BOX_WIDTH else DOWN
}

private fun groups(diagram: Diagram): List<Diagram> {
    val near =
        (diagram.edges.map { it.from to it.to } + diagram.edges.map { it.to to it.from })
            .groupBy({ it.first }, { it.second })
    val seen = mutableSetOf<String>()
    return diagram.nodes
        .mapNotNull { start ->
            if (!seen.add(start.id)) return@mapNotNull null
            val members = mutableSetOf(start.id)
            val queue = ArrayDeque(listOf(start.id))
            while (queue.isNotEmpty()) {
                near[queue.removeFirst()].orEmpty().filter(seen::add).forEach {
                    members += it
                    queue += it
                }
            }
            diagram.copy(
                nodes = diagram.nodes.filter { it.id in members },
                edges = diagram.edges.filter { it.from in members },
            )
        }.sortedByDescending { it.nodes.size }
}

private fun layers(diagram: Diagram): Map<String, Point> {
    val links = forward(diagram)
    val rank = diagram.nodes.associate { it.id to 0 }.toMutableMap()
    repeat(diagram.nodes.size) {
        links.forEach { (from, to) -> rank[to] = max(rank.getValue(to), rank.getValue(from) + 1) }
    }
    val rows =
        diagram.nodes
            .map { it.id }
            .groupBy { rank.getValue(it) }
            .toSortedMap()
            .values
            .map { it.toMutableList() }
    val near = (links + links.map { it.second to it.first }).groupBy({ it.first }, { it.second })
    // Each node goes near the average place of what it is linked with, a few times over, to untangle.
    val at = mutableMapOf<String, Float>()
    rows.forEach { row -> row.forEachIndexed { i, id -> at[id] = i - (row.size - 1) / 2f } }
    repeat(PASSES) {
        rows.forEach { row ->
            row.sortBy { id ->
                near[id]
                    .orEmpty()
                    .map { at.getValue(it) }
                    .average()
                    .let { if (it.isNaN()) 0.0 else it }
            }
            row.forEachIndexed { i, id -> at[id] = i - (row.size - 1) / 2f }
        }
    }
    // A very wide layer is folded into several lines so that it can be read.
    val widest = max(PASSES, kotlin.math.ceil(kotlin.math.sqrt(diagram.nodes.size.toDouble())).toInt() + 2)
    val byId = diagram.nodes.associateBy { it.id }
    val places = mutableMapOf<String, Point>()
    var y = 0f
    rows.flatMap { it.chunked(widest) }.forEach { row ->
        val height = row.maxOf { boxHeight(byId.getValue(it)) }
        row.forEachIndexed { i, id ->
            places[id] = Point((i - (row.size - 1) / 2f) * (BOX_WIDTH + ACROSS), y + height / 2)
        }
        y += height + DOWN
    }
    return places
}
