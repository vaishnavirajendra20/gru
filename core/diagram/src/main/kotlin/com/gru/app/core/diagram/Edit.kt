package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.NodeType
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Point
import com.gru.app.core.model.Relation

private const val MOST_TYPED = 200

/** The first id of this kind not yet in use. */
private fun unused(
    prefix: String,
    taken: List<String>,
): String = generateSequence(1) { it + 1 }.map { "$prefix$it" }.first { it !in taken }

private fun link(
    diagram: Diagram,
    from: String,
    to: String,
    relation: Relation,
    label: String = "",
): DiagramEdge {
    val directed = relation != Relation.COMPARES && relation != Relation.RELATED
    val id = unused("e", diagram.edges.map { it.id })
    return DiagramEdge(id, from, to, relation, label, directed, origin = Origin.STUDENT)
}

/** The kind a new link from a box in this diagram starts as. */
fun usualRelation(type: DiagramType): Relation =
    when (type) {
        DiagramType.MIND_MAP, DiagramType.COMPARISON -> Relation.HAS
        DiagramType.FLOWCHART, DiagramType.TIMELINE -> Relation.PRECEDES
        DiagramType.CAUSE_EFFECT -> Relation.CAUSES
        DiagramType.CONCEPT_MAP -> Relation.RELATED
    }

/**
 * The changes a student may make (plan T9.6.1). What they write is marked as theirs and no longer claims the file says
 * it. Each gives null when the result would not make sense, such as a thing being part of itself.
 */
object Edits {
    fun rename(
        diagram: Diagram,
        id: String,
        label: String,
    ): Diagram? {
        val text = label.trim().take(MOST_TYPED)
        if (text.isEmpty()) return null
        return sound(
            diagram.copy(
                nodes =
                    diagram.nodes.map {
                        if (it.id == id) it.copy(label = text, origin = Origin.STUDENT, sources = emptyList()) else it
                    },
            ),
        )
    }

    /** A new box linked from [parent], or on its own. */
    fun add(
        diagram: Diagram,
        parent: String?,
        label: String,
        at: Point?,
    ): Diagram? {
        val text = label.trim().take(MOST_TYPED)
        if (text.isEmpty()) return null
        val id = unused("n", diagram.nodes.map { it.id })
        val type = if (usualRelation(diagram.type) == Relation.PRECEDES) NodeType.STEP else NodeType.IDEA
        val node = DiagramNode(id, text, type, origin = Origin.STUDENT, at = at)
        val edges = parent?.let { diagram.edges + link(diagram, it, id, usualRelation(diagram.type)) } ?: diagram.edges
        return sound(diagram.copy(nodes = diagram.nodes + node, edges = edges))
    }

    fun connect(
        diagram: Diagram,
        from: String,
        to: String,
        relation: Relation,
    ): Diagram? {
        val there = diagram.edges.any { it.from == from && it.to == to }
        return if (there) null else sound(diagram.copy(edges = diagram.edges + link(diagram, from, to, relation)))
    }

    /** A new kind or new words for a link; it is then the student's. */
    fun relink(
        diagram: Diagram,
        id: String,
        relation: Relation,
        label: String,
    ): Diagram? {
        val old = diagram.edges.find { it.id == id } ?: return null
        val new = link(diagram, old.from, old.to, relation, label.trim().take(MOST_TYPED)).copy(id = id)
        return sound(diagram.copy(edges = diagram.edges.map { if (it.id == id) new else it }))
    }

    fun unlink(
        diagram: Diagram,
        id: String,
    ): Diagram? = sound(diagram.copy(edges = diagram.edges.filterNot { it.id == id }))

    /**
     * Takes a box out. In a mind map what only hangs from it goes too; in a process the steps before are joined to the
     * steps after.
     */
    fun remove(
        diagram: Diagram,
        id: String,
    ): Diagram? {
        val gone = if (diagram.type == DiagramType.MIND_MAP) branch(diagram, id) else setOf(id)
        val kept = diagram.edges.filterNot { it.from in gone || it.to in gone }
        val joined =
            if (diagram.type == DiagramType.FLOWCHART || diagram.type == DiagramType.TIMELINE) {
                bridged(diagram.copy(edges = kept), diagram.edges, id)
            } else {
                kept
            }
        return sound(diagram.copy(nodes = diagram.nodes.filterNot { it.id in gone }, edges = joined))
    }

    fun move(
        diagram: Diagram,
        id: String,
        to: Point,
    ): Diagram = diagram.copy(nodes = diagram.nodes.map { if (it.id == id) it.copy(at = to) else it })

    /** Lets the app place every box again. */
    fun tidy(diagram: Diagram): Diagram = diagram.copy(nodes = diagram.nodes.map { it.copy(at = null) })

    private fun branch(
        diagram: Diagram,
        id: String,
    ): Set<String> {
        val gone = mutableSetOf(id)
        val queue = ArrayDeque(listOf(id))
        while (queue.isNotEmpty()) {
            val from = queue.removeFirst()
            diagram.edges.filter { it.from == from && gone.add(it.to) }.forEach { queue.add(it.to) }
        }
        return gone
    }

    private fun bridged(
        without: Diagram,
        before: List<DiagramEdge>,
        id: String,
    ): List<DiagramEdge> {
        var result = without
        before.filter { it.to == id }.forEach { into ->
            before.filter { it.from == id && it.to != into.from }.forEach { out ->
                result = result.copy(edges = result.edges + link(result, into.from, out.to, Relation.PRECEDES, into.label))
            }
        }
        return result.edges
    }

    private fun sound(diagram: Diagram): Diagram? = diagram.takeIf { problems(it).isEmpty() }
}

/** What can be taken back and done again, the newest last. */
class History(
    private val most: Int = 50,
) {
    private val past = ArrayDeque<Diagram>()
    private val undone = ArrayDeque<Diagram>()

    val canUndo get() = past.isNotEmpty()
    val canRedo get() = undone.isNotEmpty()

    /** Call with the diagram as it was before a change. */
    fun changed(before: Diagram) {
        past.addLast(before)
        if (past.size > most) past.removeFirst()
        undone.clear()
    }

    fun undo(now: Diagram): Diagram = past.removeLastOrNull()?.also { undone.addLast(now) } ?: now

    fun redo(now: Diagram): Diagram = undone.removeLastOrNull()?.also { past.addLast(now) } ?: now
}
