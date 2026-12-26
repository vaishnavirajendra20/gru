package com.gru.app.core.learning

import com.gru.app.core.diagram.Extraction
import com.gru.app.core.diagram.Found
import com.gru.app.core.diagram.conceptKey
import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.LinkKind
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation
import com.gru.app.core.model.StudyConcept

private const val SHORTEST = 3
private const val LONGEST = 40
private const val MOST_WORDS = 4

/** The ideas of one file, ready to keep. */
data class Gathered(
    val concepts: List<StudyConcept>,
    val sources: List<ConceptSource>,
    val links: List<ConceptLink> = emptyList(),
)

object Concepts {
    /** Short names only: a long run of words read as a "term" is a sentence, not an idea. */
    fun gather(extraction: Extraction): Gathered {
        val kept =
            extraction.ideas.filter {
                val key = conceptKey(it.term)
                key.length in SHORTEST..LONGEST && key.split(' ').size <= MOST_WORDS && key.any(Char::isLetter)
            }
        val concepts = kept.map { StudyConcept(conceptKey(it.term), it.term) }.distinctBy { it.id }
        val sources =
            kept.flatMap { idea ->
                idea.sources.map {
                    ConceptSource(conceptKey(idea.term), it.documentId, it.page, it.quote, it.quote == idea.explanation)
                }
            }
        val known = concepts.map { it.id }.toSet()
        val links = extraction.links.map(::link).filter { it.from in known && it.to in known }
        return Gathered(concepts, sources.distinctBy { Triple(it.conceptId, it.documentId, it.quote) }, links)
    }

    /** "A depends on B" makes B a need of A; every other link the file states only relates the two. */
    private fun link(found: Found): ConceptLink {
        val needs = found.relation == Relation.DEPENDS_ON
        return ConceptLink(
            conceptKey(if (needs) found.to else found.from),
            conceptKey(if (needs) found.from else found.to),
            if (needs) LinkKind.PREREQUISITE else LinkKind.RELATED,
            Origin.SOURCE,
            found.confidence,
            found.source.quote,
            found.source.documentId,
        )
    }
}

private fun words(text: String) =
    text
        .lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .map(::conceptKey)
        .filter(String::isNotEmpty)

/** The [most] longest-named concepts whose names stand in [text], singular and plural alike. */
fun mentioned(
    text: String,
    concepts: List<StudyConcept>,
    most: Int = 3,
): List<StudyConcept> {
    val said = words(text).joinToString(" ", " ", " ")
    return concepts
        .filter { concept -> words(concept.id).let { it.isNotEmpty() && it.joinToString(" ", " ", " ") in said } }
        .sortedByDescending { it.id.length }
        .take(most)
}
