package com.gru.app.core.diagram

import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation

/** A piece of a file to read ideas from. */
data class Passage(
    val documentId: String,
    val page: Int,
    val chunkId: String,
    val text: String,
    /** The headings above it, outermost first. */
    val headings: List<String> = emptyList(),
)

/** One link found between two ideas, with the sentence that says so. [confidence] is how sure the rule is. */
data class Found(
    val from: String,
    val relation: Relation,
    val to: String,
    val source: DiagramSource,
    val origin: Origin = Origin.SOURCE,
    val confidence: Float = 1f,
    val label: String = "",
)

/** An idea and, when the file says what it is, that sentence. */
data class Idea(
    val term: String,
    val explanation: String?,
    val sources: List<DiagramSource>,
)

data class Extraction(
    val ideas: List<Idea>,
    val links: List<Found>,
)

/** A link before it is tied to its sentence. */
internal data class Link(
    val from: String,
    val relation: Relation,
    val to: String,
    val confidence: Float,
    val label: String = "",
)

private const val MAX_QUOTE = 240

/**
 * Reads links from the wording of sentences (plan T9.1.1). Rules only: nothing is inferred that a sentence does not
 * say, so a causal link always has the sentence with its causal words as evidence.
 */
object Extractor {
    fun read(passages: List<Passage>): Extraction {
        val links = mutableListOf<Found>()
        val explained = linkedMapOf<String, Idea>()
        passages.forEach { passage ->
            var previous: String? = null
            sentences(passage.text).forEach { sentence ->
                val source = DiagramSource(passage.documentId, passage.page, passage.chunkId, sentence.take(MAX_QUOTE))
                val found = Patterns.read(sentence, previous)
                links += found.map { Found(it.from, it.relation, it.to, source, Origin.SOURCE, it.confidence, it.label) }
                Patterns.defined(sentence)?.let { term ->
                    explained.getOrPut(key(term)) { Idea(term, sentence.take(MAX_QUOTE), listOf(source)) }
                }
                previous = sentence
            }
        }
        val kept = links.filter { key(it.from) != key(it.to) }.distinctBy { Triple(key(it.from), it.relation, key(it.to)) }
        val ideas = linkedMapOf<String, Idea>()
        ideas.putAll(explained)
        kept.forEach { link ->
            listOf(link.from, link.to).forEach { term ->
                val known = ideas[key(term)]
                if (known == null) {
                    ideas[key(term)] = Idea(term, null, listOf(link.source))
                } else if (link.source !in known.sources) {
                    ideas[key(term)] = known.copy(sources = known.sources + link.source)
                }
            }
        }
        return Extraction(ideas.values.toList(), kept)
    }
}
