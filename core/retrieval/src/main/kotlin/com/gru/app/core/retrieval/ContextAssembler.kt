package com.gru.app.core.retrieval

import com.gru.app.core.model.ContextBudget
import com.gru.app.core.model.ContextEvidence
import com.gru.app.core.model.ContextPackage
import com.gru.app.core.model.DOUBTFUL_CONFIDENCE
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.EvidenceLabel
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SourceRef

/**
 * How many of the best passages are widened with the text around them. Two answered fewer questions than none; one
 * answered about as well (D-043). DRAFT, from the seed set.
 */
private const val WIDENED = 1

/** The markers put around a passage in the request. */
private const val MARKER_TOKENS = 12

private const val DEFAULT_WINDOW = 2048
private const val CHARS_PER_TOKEN = 3

private val SPACES = Regex("""\s+""")

/** A passage that may become evidence. */
data class Candidate(
    val hit: SearchHit,
    val label: EvidenceLabel = EvidenceLabel.ORIGINAL,
)

/** The text kept of the request: [fixed] is everything but the passages, [reserved] is for the answer. */
data class Spend(
    val fixed: Int,
    val reserved: Int,
)

/**
 * Chooses and fits the evidence for one request (plan Part 3.8). The same input gives the same package. Passages are
 * taken in the order retrieval ranked them, which is where relevance and variety are decided.
 */
class ContextAssembler(
    private val neighbours: suspend (documentId: String, position: Int) -> List<DocumentChunk> = { _, _ -> emptyList() },
    private val window: () -> Int? = { null },
    val count: suspend (String) -> Int = { it.length / CHARS_PER_TOKEN },
) {
    private class Passage(
        val candidate: Candidate,
        var chunks: List<DocumentChunk>,
        var tokens: Int,
    )

    suspend fun assemble(
        task: String,
        candidates: List<Candidate>,
        spend: Spend,
    ): ContextPackage {
        val contextWindow = window() ?: DEFAULT_WINDOW
        var room = contextWindow - spend.reserved - spend.fixed
        val chosen = mutableListOf<Passage>()
        for (candidate in usable(candidates)) {
            val tokens = count(textOf(listOf(candidate.hit.chunk))) + MARKER_TOKENS
            // One that does not fit is passed over; a shorter one further down may.
            if (tokens <= room) {
                room -= tokens
                chosen += Passage(candidate, listOf(candidate.hit.chunk), tokens)
            }
        }
        for (passage in chosen.take(WIDENED)) room -= widen(passage, chosen, room)
        val evidence = chosen.mapIndexed { i, passage -> evidence("C${i + 1}", passage) }
        return ContextPackage(task, evidence, ContextBudget(contextWindow, spend.reserved, contextWindow - spend.reserved - room))
    }

    /**
     * Without repeats, without text the recogniser was unsure of when there is better, and with no summary unless the
     * student's own text is there too: a summary leads to evidence and is not evidence by itself.
     */
    private fun usable(candidates: List<Candidate>): List<Candidate> {
        val kept = mutableListOf<Pair<Candidate, String>>()
        for (candidate in candidates) {
            val text = plain(candidate.hit.chunk.text)
            if (text.isNotEmpty() && kept.none { text in it.second }) kept += candidate to text
        }
        val all = kept.map { it.first }
        val sure = all.filterNot { doubtful(it.hit.chunk) }.ifEmpty { all }
        return if (sure.any { it.label != EvidenceLabel.AI_SUMMARY }) sure else emptyList()
    }

    /** Adds the chunks before and after, from the same page and section. Returns the tokens added. */
    private suspend fun widen(
        passage: Passage,
        chosen: List<Passage>,
        room: Int,
    ): Int {
        val hit = passage.candidate.hit.chunk
        val taken = chosen.flatMap { it.chunks }.map { it.documentId to it.position }.toSet()
        val around =
            neighbours(hit.documentId, hit.position).filter {
                it.page == hit.page && it.sectionId == hit.sectionId && it.version == hit.version &&
                    (it.documentId to it.position) !in taken && !doubtful(it)
            }
        var added = 0
        for (chunk in around) {
            val wider = (passage.chunks + chunk).sortedBy { it.position }
            val tokens = count(textOf(wider)) + MARKER_TOKENS
            val more = tokens - passage.tokens
            if (added + more <= room) {
                passage.chunks = wider
                passage.tokens = tokens
                added += more
            }
        }
        return added
    }

    private fun evidence(
        id: String,
        passage: Passage,
    ): ContextEvidence {
        val hit = passage.candidate.hit
        val source = SourceRef(hit.chunk.documentId, hit.documentTitle, hit.chunk.page, passage.chunks.map { it.position })
        return ContextEvidence(passage.candidate.label, id, textOf(passage.chunks), source, hit.score)
    }

    /** The passage under the headings it stands below, when it does not already say them. */
    private fun textOf(chunks: List<DocumentChunk>): String {
        val body = chunks.joinToString("\n") { it.text }
        val path = chunks.first().sectionPath
        return if (path.isBlank() || body.startsWith(path.substringAfterLast(" > "))) body else "$path\n$body"
    }

    private fun doubtful(chunk: DocumentChunk) = (chunk.confidence ?: 1f) < DOUBTFUL_CONFIDENCE

    private fun plain(text: String) = text.lowercase().replace(SPACES, " ").trim()
}
