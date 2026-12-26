package com.gru.app.core.learning

import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.LinkKind
import com.gru.app.core.model.Origin
import com.gru.app.core.model.StudyConcept

private const val GUESSED = 0.5f

/** Which topics lead to which (T10.5.1). Links the student removed are not part of it. */
class ConceptGraph(
    links: List<ConceptLink>,
) {
    val links = links.filterNot { it.removed }
    private val before = this.links.filter { it.kind == LinkKind.PREREQUISITE }.groupBy { it.to }

    /** What the topic is said or guessed to need first. */
    fun prerequisites(conceptId: String): List<ConceptLink> = before[conceptId].orEmpty()

    /** True when making [from] a need of [to] would have a topic need itself. */
    fun wouldLoop(
        from: String,
        to: String,
    ): Boolean = from == to || to in allBefore(from)

    private fun allBefore(conceptId: String): Set<String> {
        val found = mutableSetOf<String>()
        val open = ArrayDeque(listOf(conceptId))
        while (open.isNotEmpty()) {
            prerequisites(open.removeFirst()).forEach { if (found.add(it.from)) open.add(it.from) }
        }
        return found
    }

    /** [ids] with what is needed first ahead of what needs it, otherwise in the order given (T10.5.3). */
    fun learningOrder(ids: List<String>): List<String> {
        val wanted = ids.toSet()
        val placed = linkedSetOf<String>()

        fun place(
            id: String,
            path: Set<String>,
        ) {
            if (id in placed || id in path) return
            prerequisites(id).filter { it.from in wanted }.forEach { place(it.from, path + id) }
            placed.add(id)
        }
        ids.forEach { place(it, emptySet()) }
        return placed.toList()
    }

    /** What the topic needs that the student has not yet shown on their own. */
    fun gaps(
        conceptId: String,
        states: Map<String, MasteryState>,
    ): List<String> =
        prerequisites(conceptId)
            .map { it.from }
            .filter { (states[it] ?: MasteryState.NOT_ENCOUNTERED) < MasteryState.DEMONSTRATED }
}

/**
 * Guesses a need from wording: when the sentence that says what one topic is uses another topic that has a definition of
 * its own, the other is probably needed first. Marked as the app's guess, and never one that would loop.
 */
fun guessedPrerequisites(
    concepts: List<StudyConcept>,
    sources: List<ConceptSource>,
    known: List<ConceptLink>,
): List<ConceptLink> {
    val definitions = sources.filter { it.defines }
    val defined = concepts.filter { concept -> definitions.any { it.conceptId == concept.id } }
    val kept = known.toMutableList()
    return definitions.flatMap { definition ->
        mentioned(definition.quote, defined)
            .filter { it.id != definition.conceptId && it.id !in definition.conceptId && definition.conceptId !in it.id }
            .mapNotNull { other ->
                ConceptLink(
                    other.id,
                    definition.conceptId,
                    LinkKind.PREREQUISITE,
                    Origin.AI_INFERENCE,
                    GUESSED,
                    definition.quote,
                    definition.documentId,
                ).takeUnless { ConceptGraph(kept).wouldLoop(it.from, it.to) }
                    ?.also { kept.add(it) }
            }
    }
}
