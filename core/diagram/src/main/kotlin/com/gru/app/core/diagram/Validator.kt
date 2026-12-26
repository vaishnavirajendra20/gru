package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.NodeType
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation

/** More than this cannot be read on a tablet. */
const val MOST_NODES = 60
const val LONGEST_LABEL = 80

private val CAUSAL_WORDS =
    Regex(
        "\\b(caus\\w*|lead|leads|led|result\\w*|produc\\w*|because|releas\\w*|form\\w*|react\\w*|burns?|converted|changed" +
            "|turned|transferred|speeds? up|slows?|faster|increas\\w*|reduc\\w*|lets?|allows?|brings?|gives? rise|due to)\\b",
        RegexOption.IGNORE_CASE,
    )

/** True when a sentence has wording that states a cause, not merely that two things go together. */
fun statesCause(quote: String): Boolean = CAUSAL_WORDS.containsMatchIn(quote)

/**
 * What is wrong with a diagram (plan T9.2.2). Nothing that returns a problem is drawn. [chunks] are the passages that
 * exist, for checking where a diagram says it read things; null when there is nothing to check against.
 */
fun problems(
    diagram: Diagram,
    chunks: Set<String>? = null,
): List<String> = nodeProblems(diagram, chunks) + edgeProblems(diagram, chunks) + shapeProblems(diagram) + flowProblems(diagram)

private fun nodeProblems(
    diagram: Diagram,
    chunks: Set<String>?,
): List<String> =
    buildList {
        if (diagram.nodes.isEmpty()) add("there is nothing in it")
        if (diagram.nodes.size > MOST_NODES) add("more than $MOST_NODES nodes")
        if (diagram.nodes
                .map { it.id }
                .toSet()
                .size != diagram.nodes.size
        ) {
            add("two nodes share an id")
        }
        if (diagram.nodes.any { it.id.isBlank() || it.label.isBlank() }) add("a node has no id or no label")
        // The student may write what they like; what the app writes must be readable.
        if (diagram.nodes.any { it.origin != Origin.STUDENT && it.label.length > LONGEST_LABEL }) add("a label is too long")
        if (chunks != null && diagram.nodes.any { node -> node.sources.any { it.chunkId !in chunks } }) {
            add("a node names a passage that is not there")
        }
    }

private fun edgeProblems(
    diagram: Diagram,
    chunks: Set<String>?,
): List<String> =
    buildList {
        val ids = diagram.nodes.map { it.id }.toSet()
        val edges = diagram.edges
        if (edges.map { it.id }.toSet().size != edges.size) add("two links share an id")
        if (edges.any { it.from !in ids || it.to !in ids }) add("a link has an end that is not there")
        if (edges.any { it.from == it.to }) add("a node is linked to itself")
        addAll(RULES.filter { (_, broken) -> edges.any(broken) }.map { it.first })
        if (chunks != null && edges.any { edge -> edge.sources.any { it.chunkId !in chunks } }) {
            add("a link names a passage that is not there")
        }
    }

/** What no link may be. */
private val RULES: List<Pair<String, (DiagramEdge) -> Boolean>> =
    listOf(
        "a link claims to be from the file without saying where" to
            { edge -> edge.origin == Origin.SOURCE && edge.relation != Relation.HAS && edge.sources.isEmpty() },
        "a cause is claimed that no sentence states" to ::unproven,
        "a comparison points one way" to { edge -> edge.relation == Relation.COMPARES && edge.directed },
        "a cause or a step has no direction" to
            { edge -> (edge.relation == Relation.CAUSES || edge.relation == Relation.PRECEDES) && !edge.directed },
    )

private fun unproven(edge: DiagramEdge): Boolean =
    edge.relation == Relation.CAUSES && edge.origin == Origin.SOURCE && edge.sources.none { statesCause(it.quote) }

private fun shapeProblems(diagram: Diagram): List<String> =
    buildList {
        if (loops(diagram, setOf(Relation.IS_A, Relation.PART_OF))) add("something is a kind or a part of itself")
        // A mind map the student has rearranged is theirs; the rule is for what the app draws.
        val theirs = diagram.edges.any { it.origin == Origin.STUDENT }
        if (diagram.type == DiagramType.MIND_MAP && !theirs) {
            val into = diagram.edges.groupingBy { it.to }.eachCount()
            if (into.values.any { it > 1 }) add("a branch of a mind map has two parents")
            if (diagram.nodes.count { it.id !in into } != 1 && diagram.nodes.isNotEmpty()) add("a mind map needs one centre")
            if (loops(diagram, Relation.entries.toSet())) add("a mind map goes round in a circle")
        }
    }

/**
 * A process the app drew from start to end must get there from every step (plan T9.4.2). A chart the student has
 * changed is theirs, and one made of "comes before" links alone has no start or end to check.
 */
private fun flowProblems(diagram: Diagram): List<String> {
    val start = diagram.nodes.find { it.type == NodeType.START }
    val theirs = diagram.nodes.any { it.origin == Origin.STUDENT } || diagram.edges.any { it.origin == Origin.STUDENT }
    if (start == null || theirs) return emptyList()
    val next = diagram.edges.groupBy { it.from }
    val back = diagram.edges.groupBy({ it.to }, { it.from })
    val end = diagram.nodes.filter { it.type == NodeType.END }.map { it.id }
    val reached = reach(listOf(start.id)) { id -> next[id].orEmpty().map { it.to } }
    val finishes = reach(end) { id -> back[id].orEmpty() }
    return buildList {
        if (end.isEmpty()) add("the process has no end")
        if (diagram.nodes.any { it.id !in reached }) add("a step cannot be got to from the start")
        if (diagram.nodes.any { it.id !in finishes }) add("a step leads nowhere")
        val choices = diagram.nodes.filter { it.type == NodeType.DECISION }.map { next[it.id].orEmpty() }
        if (choices.any { out -> out.size < 2 || out.any { it.label.isBlank() } }) {
            add("a choice needs two labelled ways out")
        }
    }
}

private fun reach(
    from: List<String>,
    next: (String) -> List<String>,
): Set<String> {
    val seen = from.toMutableSet()
    val queue = ArrayDeque(from)
    while (queue.isNotEmpty()) next(queue.removeFirst()).filter(seen::add).forEach(queue::add)
    return seen
}

/** True when following the links of these kinds from some node comes back to it. */
internal fun loops(
    diagram: Diagram,
    kinds: Set<Relation>,
): Boolean {
    val next = diagram.edges.filter { it.relation in kinds }.groupBy({ it.from }, { it.to })
    val done = mutableSetOf<String>()
    val open = mutableSetOf<String>()

    fun visit(id: String): Boolean {
        if (id in done) return false
        if (!open.add(id)) return true
        val found = next[id].orEmpty().any(::visit)
        open.remove(id)
        done.add(id)
        return found
    }
    return diagram.nodes.any { visit(it.id) }
}
