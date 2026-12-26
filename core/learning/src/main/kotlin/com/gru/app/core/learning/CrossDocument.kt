package com.gru.app.core.learning

import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.StudyConcept
import com.gru.app.core.retrieval.ConflictCheck

private val FILLER = "a an and are as at be by for from in is it its of on or that the this to was were with".split(' ').toSet()

enum class Agreement {
    SAME_WORDS,
    DIFFERENT_WORDS,

    /** The same wording with a different number or a "not": the files cannot both be right. */
    DISAGREE,
}

/** A topic that more than one file defines, with each file's sentence kept apart and cited (T10.8.1). */
data class SharedDefinition(
    val concept: StudyConcept,
    val sources: List<ConceptSource>,
    val agreement: Agreement,
)

/** Two files that give the same definition different names. */
data class OtherName(
    val first: StudyConcept,
    val second: StudyConcept,
)

/** What two files have in common and what only one of them covers (T10.8.2). */
data class Comparison(
    val shared: List<StudyConcept>,
    val onlyFirst: List<StudyConcept>,
    val onlySecond: List<StudyConcept>,
)

object CrossDocument {
    fun definitions(
        concepts: List<StudyConcept>,
        sources: List<ConceptSource>,
    ): List<SharedDefinition> {
        val by = sources.filter { it.defines }.groupBy { it.conceptId }
        return concepts
            .mapNotNull { concept ->
                val each = by[concept.id].orEmpty().distinctBy { it.documentId }
                if (each.size < 2) return@mapNotNull null
                SharedDefinition(concept, each, agreement(concept, each))
            }.sortedWith(compareByDescending<SharedDefinition> { it.agreement }.thenBy { it.concept.id })
    }

    private fun agreement(
        concept: StudyConcept,
        sources: List<ConceptSource>,
    ): Agreement =
        when {
            ConflictCheck.find(concept.name, sources.map { it.documentId to it.quote }) != null -> Agreement.DISAGREE
            sources.map { words(it.quote) }.distinct().size == 1 -> Agreement.SAME_WORDS
            else -> Agreement.DIFFERENT_WORDS
        }

    private fun words(text: String) =
        text
            .lowercase()
            .split(Regex("[^\\p{L}\\p{N}.]+"))
            .map { it.trim('.') }
            .filter { it.isNotEmpty() && it !in FILLER }

    /** Only an exact match of what is said, once the name is taken out, and only across different files. */
    fun otherNames(
        concepts: List<StudyConcept>,
        sources: List<ConceptSource>,
    ): List<OtherName> {
        val named = concepts.associateBy { it.id }
        return sources
            .filter { it.defines && it.conceptId in named }
            .groupBy { words(it.quote) - words(named.getValue(it.conceptId).name).toSet() }
            .filterKeys { it.size >= 2 }
            .values
            .flatMap { same ->
                same.zipWithNext().filter { (a, b) -> a.conceptId != b.conceptId && a.documentId != b.documentId }
            }.map { (a, b) -> OtherName(named.getValue(a.conceptId), named.getValue(b.conceptId)) }
            .distinct()
    }

    fun compare(
        concepts: List<StudyConcept>,
        sources: List<ConceptSource>,
        first: String,
        second: String,
    ): Comparison {
        val inFirst = sources.filter { it.documentId == first }.map { it.conceptId }.toSet()
        val inSecond = sources.filter { it.documentId == second }.map { it.conceptId }.toSet()
        return Comparison(
            concepts.filter { it.id in inFirst && it.id in inSecond },
            concepts.filter { it.id in inFirst && it.id !in inSecond },
            concepts.filter { it.id in inSecond && it.id !in inFirst },
        )
    }
}
