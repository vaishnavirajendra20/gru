package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation

/** A link whose sentence does not bear it out, and why. */
data class Unsupported(
    val edge: DiagramEdge,
    val reason: String,
)

/**
 * Lists the links said to be from the file that its sentence does not support (plan T9.5.3): no sentence, a sentence
 * that names neither end, or a cause without causal wording.
 */
fun audit(diagram: Diagram): List<Unsupported> {
    val names = diagram.nodes.associate { it.id to it.label }
    return diagram.edges
        .filter { it.origin == Origin.SOURCE && it.relation != Relation.HAS }
        .mapNotNull { edge ->
            val quotes = edge.sources.map { it.quote }
            val ends = listOfNotNull(names[edge.from], names[edge.to])
            val reason =
                when {
                    quotes.isEmpty() -> "no sentence"
                    edge.relation == Relation.PRECEDES -> null
                    quotes.none { quote -> ends.any { named(quote, it) } } -> "the sentence names neither end"
                    edge.relation == Relation.CAUSES && quotes.none(::statesCause) -> "no causal wording"
                    else -> null
                }
            reason?.let { Unsupported(edge, it) }
        }
}

/** True when the sentence has the label's last word, which is what the thing is. */
private fun named(
    quote: String,
    label: String,
): Boolean = key(label).substringAfterLast(' ') in quote.lowercase()
