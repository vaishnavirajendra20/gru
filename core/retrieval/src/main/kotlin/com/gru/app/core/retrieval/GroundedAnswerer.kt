package com.gru.app.core.retrieval

import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.Role
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.Checked
import com.gru.app.core.reliability.CitationCheck
import com.gru.app.core.reliability.CitedAnswer
import com.gru.app.core.reliability.Claim
import com.gru.app.core.reliability.GroundednessCheck
import com.gru.app.core.reliability.MetricKey
import com.gru.app.core.reliability.Outcome
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.SourcePassage
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.reliability.VerificationPass
import com.gru.app.core.reliability.verify
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val MAX_ANSWER_TOKENS = 384

// A retry sends the refused reply back with what was wrong with it; room is kept so that it still fits.
private const val RETRY_TOKENS = 256

/** The words around the passages and the question, and the role markers. */
private const val FRAME_TOKENS = 24

// An answer with no word this long, for example "x = 4", gives the word-overlap check nothing to compare.
private const val JUDGED_WORD = 4

private val INLINE_CITATION = Regex("""\[(C\d+)]""")
private val LONG_WORD = Regex("""\p{L}{$JUDGED_WORD,}""")

/** The words of the answer have to come from the passages it cites, not just from any passage it was shown. */
private val groundedInCited =
    VerificationPass<CitedAnswer> { answer ->
        val cited = answer.claims.map { it.citationId }.toSet()
        GroundednessCheck.check(answer.copy(sources = answer.sources.filter { it.citationId in cited }))
    }

private const val SCHEMA =
    """{"type":"object","additionalProperties":false,"required":["answer","citations","notFound"],"properties":{""" +
        """"answer":{"type":"string","maxLength":1500},"notFound":{"type":"boolean"},""" +
        """"citations":{"type":"array","maxItems":4,"items":{"type":"object","additionalProperties":false,""" +
        """"required":["citationId"],"properties":{"citationId":{"type":"string"},"quote":{"type":"string"}}}}}}"""

/** A source the answer cites: [id] as the model saw it, and where it is in the student's files. */
data class AnswerCitation(
    val id: String,
    val hit: SearchHit,
    val quote: String?,
)

sealed interface GroundedResult {
    /** Every citation was checked against the passage it names. */
    data class Answered(
        val text: String,
        val citations: List<AnswerCitation>,
    ) : GroundedResult

    /** The files do not contain it: [byModel] after reading the passages, otherwise nothing matched. */
    data class NotInFiles(
        val byModel: Boolean,
        val passages: List<SearchHit>,
    ) : GroundedResult

    /** The model's reply could not be checked, so it is not shown; the student can read [passages]. */
    data class Unverified(
        val passages: List<SearchHit>,
    ) : GroundedResult

    data class Failed(
        val error: AppError,
    ) : GroundedResult

    /** Counted from the library, not asked of the model. */
    data class Counted(
        val what: Counting,
        val number: Int,
    ) : GroundedResult

    /** The question is about the student's own work, which is not recorded yet. */
    data object NoHistory : GroundedResult
}

private val ANSWER_START = Regex(""""answer"\s*:\s*"""")
private val ESCAPES = mapOf('n' to '\n', 't' to ' ')

/** What a reply that is still being written says so far in its "answer" field. */
internal fun draftAnswer(reply: String): String {
    val start = ANSWER_START.find(reply) ?: return ""
    val out = StringBuilder()
    var escaped = false
    for (c in reply.substring(start.range.last + 1)) {
        when {
            escaped -> out.append(ESCAPES[c] ?: c).also { escaped = false }
            c == '\\' -> escaped = true
            c == '"' -> break
            else -> out.append(c)
        }
    }
    return out.toString()
}

/** Answers a question from the student's files only, with checked citations (plan Part 2.14). */
class GroundedAnswerer(
    private val retrieve: suspend (question: String, scope: RetrievalScope) -> Retrieval,
    private val generator: StructuredGenerator,
    private val modelId: () -> String?,
    private val metrics: ReliabilityMetrics,
    private val assembler: ContextAssembler = ContextAssembler(),
) {
    suspend fun answer(
        question: String,
        documentId: String? = null,
        onDraft: (String) -> Unit = {},
    ): GroundedResult {
        val found = retrieve(question, RetrievalScope.of(documentId))
        if (found.route == Route.HISTORY) return GroundedResult.NoHistory
        found.counting?.let { return GroundedResult.Counted(it, found.count) }
        // Nothing close enough: the model is not asked, so it cannot fill the gap from memory.
        if (found.hits.isEmpty()) return GroundedResult.NotInFiles(byModel = false, passages = found.hits)
        return ask(found.ask ?: question, found.hits, onDraft)
    }

    private suspend fun ask(
        question: String,
        found: List<SearchHit>,
        onDraft: (String) -> Unit,
    ): GroundedResult {
        val sources = sourcesFor(question, found)
        // Only a question too long to leave room for any passage gets here.
        if (sources.isEmpty()) return GroundedResult.Failed(AppError.PromptTooLong)
        val hits = sources.values.toList()
        val reply =
            generator.generate(specFor(question, sources), onReply = { onDraft(draftAnswer(it)) }) { problems(it, sources) }
        return when (reply) {
            is Structured.Ok -> {
                checked(reply.value, sources)
            }

            is Structured.Fallback -> {
                if (reply.error == AppError.InvalidOutput) {
                    GroundedResult.Unverified(hits)
                } else {
                    GroundedResult.Failed(reply.error)
                }
            }
        }
    }

    /** The passages as the model is given them, by citation id; each keeps the place it was found at. */
    private suspend fun sourcesFor(
        question: String,
        hits: List<SearchHit>,
    ): Map<String, SearchHit> {
        val fixed = assembler.count(Prompts.text(Prompts.GROUNDED_ANSWER)) + assembler.count(question) + FRAME_TOKENS
        val spend = Spend(fixed, MAX_ANSWER_TOKENS + RETRY_TOKENS)
        val made = assembler.assemble(question, hits.map { Candidate(it) }, spend)
        return made.evidence.associate { evidence ->
            val hit = hits.first { it.chunk.documentId == evidence.source.documentId && it.chunk.position in evidence.source.positions }
            evidence.citationId to hit.copy(chunk = hit.chunk.copy(text = evidence.text))
        }
    }

    private fun specFor(
        question: String,
        sources: Map<String, SearchHit>,
    ): PromptSpec {
        val blocks = sources.entries.joinToString("\n") { PromptGuard.block(it.key, UntrustedText(it.value.chunk.text)) }
        return PromptSpec(
            systemPrompt = Prompts.GROUNDED_ANSWER,
            turns = listOf(ChatMessage(Role.USER, "$blocks\n\nQuestion: $question")),
            maxTokens = MAX_ANSWER_TOKENS,
            preset = SamplingPreset.PRECISE,
            outputSchema = SCHEMA,
            // Constrained decoding made Qwen3 0.6B answer ", " and notFound to everything (D-032).
            shapeInPrompt = true,
        )
    }

    /** What a schema cannot say; the model is told and may try again. */
    private suspend fun problems(
        value: JsonObject,
        sources: Map<String, SearchHit>,
    ): List<String> {
        if (notFound(value)) return emptyList()
        val claims = claims(value)
        val answer = text(value)
        return when {
            answer.isBlank() -> {
                listOf("answer is empty but notFound is false")
            }

            claims.isEmpty() -> {
                listOf("it cites no source")
            }

            CitationCheck.check(cited(answer, claims, sources)) != null -> {
                listOf("a citationId is not one of ${sources.keys}, or a quote is not in its source")
            }

            else -> {
                emptyList()
            }
        }
    }

    private suspend fun checked(
        value: JsonObject,
        sources: Map<String, SearchHit>,
    ): GroundedResult {
        val hits = sources.values.toList()
        val key = MetricKey(modelId().orEmpty(), Prompts.GROUNDED_ANSWER)
        if (notFound(value)) {
            metrics.record(key, Outcome.ABSTAINED)
            return GroundedResult.NotInFiles(byModel = true, passages = hits)
        }
        val answer = text(value)
        val claims = claims(value)
        val judged = LONG_WORD.containsMatchIn(answer)
        val passes: List<VerificationPass<CitedAnswer>> =
            listOfNotNull(CitationCheck, groundedInCited.takeIf { judged })
        return when (verify(cited(answer, claims, sources), passes, metrics, key)) {
            is Checked.Rejected -> {
                GroundedResult.Unverified(hits)
            }

            is Checked.Passed -> {
                val citations =
                    claims.distinctBy { it.citationId }.map {
                        AnswerCitation(it.citationId, sources.getValue(it.citationId), it.quote)
                    }
                GroundedResult.Answered(answer, citations)
            }
        }
    }

    private fun cited(
        answer: String,
        claims: List<Claim>,
        sources: Map<String, SearchHit>,
    ) = CitedAnswer(answer, claims, sources.map { SourcePassage(it.key, UntrustedText(it.value.chunk.text)) })

    private fun notFound(value: JsonObject) = value.getValue("notFound").jsonPrimitive.booleanOrNull == true

    private fun text(value: JsonObject) =
        value
            .getValue("answer")
            .jsonPrimitive.content
            .trim()

    /** The listed citations, plus any written into the answer itself, so that those are checked too. */
    private fun claims(value: JsonObject): List<Claim> {
        val listed =
            value.getValue("citations").jsonArray.map { it.jsonObject }.map {
                val quote = it["quote"]?.jsonPrimitive?.contentOrNull
                Claim(
                    it
                        .getValue("citationId")
                        .jsonPrimitive.content
                        .trim('[', ']', ' '),
                    quote?.takeIf(String::isNotBlank),
                )
            }
        val written = INLINE_CITATION.findAll(text(value)).map { Claim(it.groupValues[1]) }
        return listed + written.filter { found -> listed.none { it.citationId == found.citationId } }
    }
}
