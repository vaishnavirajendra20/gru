package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.NodeType
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation

private const val MAP_NODES = 30
private const val BRANCHES = 8
private const val LEAVES = 5
private const val MOST_STEPS = 20
private const val MOST_EVENTS = 20
private const val MOST_ROWS = 8
private const val QUOTE = 240
private const val ROOT = "root"

/** What a diagram is made of, and [leftOut] ideas found but not shown, so that the student is told. */
data class Built(
    val diagram: Diagram,
    val leftOut: Int = 0,
)

/** Cuts a label to what fits a box, at a word. The whole sentence stays in the node's explanation. */
internal fun short(
    text: String,
    most: Int = LONGEST_LABEL,
): String {
    if (text.length <= most) return text
    val cut = text.take(most - 1)
    return cut.substringBeforeLast(' ', cut).trimEnd(',', ';', ':') + "…"
}

private fun label(term: String) = short(term.replaceFirstChar { it.uppercase() })

private fun sourceOf(
    passage: Passage,
    sentence: String,
) = DiagramSource(passage.documentId, passage.page, passage.chunkId, sentence.take(QUOTE))

/** A diagram being put together: nodes by the key of their term, so that one idea is one box. */
internal class Draft {
    val nodes = linkedMapOf<String, DiagramNode>()
    val edges = mutableListOf<DiagramEdge>()

    fun node(
        key: String,
        text: String,
        type: NodeType = NodeType.IDEA,
        explanation: String? = null,
        sources: List<DiagramSource> = emptyList(),
    ): String =
        nodes
            .getOrPut(key) { DiagramNode("n${nodes.size + 1}", label(text), type, explanation, sources) }
            .id

    fun link(
        from: String,
        to: String,
        relation: Relation,
        label: String = "",
        sources: List<DiagramSource> = emptyList(),
        origin: Origin = Origin.SOURCE,
    ) {
        val there = edges.any { it.from == from && it.to == to && it.relation == relation }
        if (from == to || there) return
        val directed = relation != Relation.COMPARES && relation != Relation.RELATED
        edges += DiagramEdge("e${edges.size + 1}", from, to, relation, label, directed, sources, origin)
    }

    fun diagram(
        type: DiagramType,
        title: String,
    ) = Diagram("", type, short(title), nodes.values.toList(), edges.toList())
}

/** Builds each kind of diagram from what was read, with rules alone (plan T9.2.3, T9.3, T9.4, T9.5). */
object Builders {
    fun build(
        type: DiagramType,
        title: String,
        passages: List<Passage>,
        extraction: Extraction,
        compare: Pair<String, String>? = null,
    ): Built? =
        when (type) {
            DiagramType.MIND_MAP -> {
                mindMap(title, passages, extraction)
            }

            DiagramType.CONCEPT_MAP -> {
                linked(type, title, extraction, extraction.links)
            }

            DiagramType.CAUSE_EFFECT -> {
                linked(type, title, extraction, extraction.links.filter { it.relation == Relation.CAUSES })
            }

            DiagramType.FLOWCHART -> {
                flowchart(title, passages, extraction)
            }

            DiagramType.TIMELINE -> {
                timeline(title, passages)
            }

            DiagramType.COMPARISON -> {
                comparison(title, passages, extraction, compare)
            }
        }

    /** The title in the middle, the file's headings around it, and under each what that part explains. */
    private fun mindMap(
        title: String,
        passages: List<Passage>,
        extraction: Extraction,
    ): Built? {
        val draft = Draft()
        val where = extraction.ideas.groupBy { idea -> idea.sources.first().chunkId }
        // A heading over everything is the file's own title: it is the middle, not a branch beside the file's name.
        val over = passages.map { it.headings.firstOrNull() }.distinct().singleOrNull()
        val sections = passages.groupBy { passage -> passage.headings.lastOrNull()?.takeIf { it != over } }
        val centre = draft.node(ROOT, over ?: title, NodeType.TOPIC)
        var shown = 0
        sections.entries.take(BRANCHES).forEach { (heading, inside) ->
            // A thing the file explains makes a better branch than one it only mentions.
            val ideas =
                inside
                    .flatMap { where[it.chunkId].orEmpty() }
                    .sortedByDescending { it.explanation != null }
                    .take(if (sections.size == 1) MAP_NODES else LEAVES)
            val parent =
                if (heading == null) centre else draft.node("h:$heading", heading, NodeType.TOPIC, sources = first(inside))
            if (heading != null) draft.link(centre, parent, Relation.HAS)
            ideas.forEach { idea ->
                val known = key(idea.term) in draft.nodes || listOfNotNull(over ?: title, heading).any { key(it) == key(idea.term) }
                if (!known && draft.nodes.size < MOST_NODES) {
                    val child = draft.node(key(idea.term), idea.term, NodeType.IDEA, idea.explanation, idea.sources.take(1))
                    draft.link(parent, child, Relation.HAS)
                    shown++
                }
            }
        }
        if (draft.nodes.size < 2) return null
        return Built(draft.diagram(DiagramType.MIND_MAP, title), extraction.ideas.size - shown)
    }

    private fun first(passages: List<Passage>) =
        passages.firstOrNull()?.let { listOf(sourceOf(it, sentences(it.text).firstOrNull().orEmpty())) }.orEmpty()

    /** The ideas with the most links and what joins them. */
    private fun linked(
        type: DiagramType,
        title: String,
        extraction: Extraction,
        links: List<Found>,
    ): Built? {
        if (links.isEmpty()) return null
        val times = links.flatMap { listOf(key(it.from), key(it.to)) }.groupingBy { it }.eachCount()
        val chosen =
            times.entries
                .sortedByDescending { it.value }
                .take(MAP_NODES)
                .map { it.key }
                .toSet()
        val ideas = extraction.ideas.associateBy { key(it.term) }
        val draft = Draft()
        links.filter { key(it.from) in chosen && key(it.to) in chosen }.forEach { link ->
            val (from, to) =
                listOf(link.from, link.to).map { term ->
                    val idea = ideas[key(term)]
                    draft.node(key(term), term, NodeType.IDEA, idea?.explanation, idea?.sources?.take(1) ?: listOf(link.source))
                }
            draft.link(from, to, link.relation, link.label, listOf(link.source), link.origin)
        }
        if (draft.edges.isEmpty()) return null
        return Built(draft.diagram(type, title), times.size - draft.nodes.size)
    }

    /** The written-out steps; without any, the "comes before" links. */
    private fun flowchart(
        title: String,
        passages: List<Passage>,
        extraction: Extraction,
    ): Built? {
        val steps = Sequences.steps(passages)
        if (steps.isEmpty()) {
            return linked(DiagramType.FLOWCHART, title, extraction, extraction.links.filter { it.relation == Relation.PRECEDES })
        }
        val draft = Draft()
        var ends = listOf(draft.node("start", "Start", NodeType.START) to "")
        steps.take(MOST_STEPS).forEachIndexed { index, step ->
            val source = listOf(sourceOf(step.passage, step.sentence))
            val type = if (step.yes == null) NodeType.STEP else NodeType.DECISION
            val id = draft.node("s$index", step.text, type, step.sentence, source)
            ends.forEach { (from, word) -> draft.link(from, id, Relation.PRECEDES, word, source) }
            ends =
                if (step.yes == null || step.no == null) {
                    listOf(id to "")
                } else {
                    listOf("yes" to step.yes, "no" to step.no).map { (word, text) ->
                        val branch = draft.node("s$index$word", text, NodeType.STEP, step.sentence, source)
                        draft.link(id, branch, Relation.PRECEDES, word, source)
                        branch to ""
                    }
                }
        }
        val end = draft.node("end", "End", NodeType.END)
        ends.forEach { (from, word) -> draft.link(from, end, Relation.PRECEDES, word, emptyList(), Origin.AI_INFERENCE) }
        return Built(draft.diagram(DiagramType.FLOWCHART, title), (steps.size - MOST_STEPS).coerceAtLeast(0))
    }

    private fun timeline(
        title: String,
        passages: List<Passage>,
    ): Built? {
        val events = Sequences.events(passages)
        if (events.size < 2) return null
        val draft = Draft()
        var before: String? = null
        events.take(MOST_EVENTS).forEachIndexed { index, event ->
            val source = listOf(sourceOf(event.passage, event.sentence))
            // The year leads the box, so it is not said again inside it.
            val what = event.text.replace(Regex("\\s+in ${event.year}\\b"), "").trimEnd('.')
            val id = draft.node("t$index", "${event.year}: $what", NodeType.STEP, event.sentence, source)
            before?.let { draft.link(it, id, Relation.PRECEDES, sources = source) }
            before = id
        }
        return Built(draft.diagram(DiagramType.TIMELINE, title), (events.size - MOST_EVENTS).coerceAtLeast(0))
    }

    /** Two things side by side: under each, the sentences of the file that are about it. */
    private fun comparison(
        title: String,
        passages: List<Passage>,
        extraction: Extraction,
        wanted: Pair<String, String>?,
    ): Built? {
        val pair =
            wanted
                ?: extraction.links.firstOrNull { it.relation == Relation.COMPARES }?.let { it.from to it.to }
                ?: return null
        val draft = Draft()
        val sides = listOf(pair.first, pair.second).map { draft.node(key(it), it, NodeType.TOPIC) }
        draft.link(sides[0], sides[1], Relation.RELATED, "compared with", origin = Origin.AI_INFERENCE)
        var left = 0
        var rows = 0
        listOf(pair.first, pair.second).forEachIndexed { side, term ->
            val named = Regex("\\b" + Regex.escape(key(term)) + "(?:e?s)?\\b", RegexOption.IGNORE_CASE)
            val about =
                passages
                    .flatMap { passage -> sentences(passage.text).map { passage to it } }
                    .filter { named.containsMatchIn(it.second) }
            about.take(MOST_ROWS).forEach { (passage, sentence) ->
                val source = listOf(sourceOf(passage, sentence))
                val id = draft.node("c$side:${rows++}", sentence, NodeType.ATTRIBUTE, sentence, source)
                draft.link(sides[side], id, Relation.HAS)
            }
            left += (about.size - MOST_ROWS).coerceAtLeast(0)
        }
        if (rows == 0) return null
        return Built(draft.diagram(DiagramType.COMPARISON, title), left)
    }
}
