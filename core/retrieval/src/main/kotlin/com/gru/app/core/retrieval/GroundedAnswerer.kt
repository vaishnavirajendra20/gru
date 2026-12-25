package com.gru.app.core.retrieval

import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.MisconceptionFinding
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.Role
import com.gru.app.core.model.SafetyKind
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.CheckFailure
import com.gru.app.core.reliability.Checked
import com.gru.app.core.reliability.CitationCheck
import com.gru.app.core.reliability.CitedAnswer
import com.gru.app.core.reliability.Claim
import com.gru.app.core.reliability.MetricKey
import com.gru.app.core.reliability.Outcome
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptRef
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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val MAX_ANSWER_TOKENS = 384
private val INLINE_CITATION = Regex("""\[(C\d+)]""")

// A retry sends the refused reply back with what was wrong with it; room is kept so that it still fits.
private const val RETRY_TOKENS = 256

/** The words around the passages and the question, and the role markers. */
private const val FRAME_TOKENS = 24

private const val SCHEMA =
    """{"type":"object","additionalProperties":false,"required":["answer","citations","notFound"],"properties":{""" +
        """"answer":{"type":"string","maxLength":1500},"notFound":{"type":"boolean"},""" +
        """"citations":{"type":"array","maxItems":4,"items":{"type":"object","additionalProperties":false,""" +
        """"required":["citationId"],"properties":{"citationId":{"type":"string"},"quote":{"type":"string"}}}}}}"""

private fun notFound(value: JsonObject) = value.getValue("notFound").jsonPrimitive.booleanOrNull == true

private fun text(value: JsonObject) =
    value
        .getValue("answer")
        .jsonPrimitive.content
        .trim()

/**
 * A source the answer cites: [id] as the model saw it, where it is in the student's files, and in [quote] the file's
 * own sentence that the answer rests on.
 */
data class AnswerCitation(
    val id: String,
    val hit: SearchHit,
    val quote: String,
)

sealed interface GroundedResult {
    /**
     * [text] is the model's explanation, of which every sentence is supported by the passages cited; [partial] is true
     * when a sentence that was not has been taken out. [passages] is everything the model was given.
     */
    data class Answered(
        val text: String,
        val citations: List<AnswerCitation>,
        val passages: List<SearchHit> = emptyList(),
        val partial: Boolean = false,
        /** Why it was taught this way, in a sentence for the student; empty when nothing was decided. */
        val why: String = "",
        /** True when the student is to be asked to say it back (plan T5.3.2). */
        val check: Boolean = false,
        /** True when [text] is the source itself, because a rewording lost something. */
        val literal: Boolean = false,
        /** The strategy that shaped it, as "id@version"; null when none did. */
        val strategy: String? = null,
    ) : GroundedResult

    /**
     * The application worked [answer] out itself (plan T6.7.1). [reading] is the calculation it ran. When [byModel]
     * the model put the student's words into that calculation, which nothing checks, so it is shown as a reading.
     */
    data class Calculated(
        val answer: String,
        val reading: String,
        val byModel: Boolean = false,
    ) : GroundedResult

    /** Two passages say different things about what was asked; both are shown and neither is picked. */
    data class Disagreement(
        val first: AnswerCitation,
        val second: AnswerCitation,
        val passages: List<SearchHit>,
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

    /** The student said something to remember and asked nothing else; [what] is each thing kept. */
    data class Remembered(
        val what: List<String>,
    ) : GroundedResult

    /** A built-in reply was given instead of an answer (safety rules); the model was not asked to teach. */
    data class Safety(
        val kind: SafetyKind,
    ) : GroundedResult

    /**
     * One step of help with a problem (plan Part 5.5). [level] is 1 to 6; at 6 [text] is the whole solution.
     * [citations] are the file's words it rests on, and [practice] a similar problem to try afterwards.
     */
    data class Guided(
        val text: String,
        val level: Int,
        val citations: List<AnswerCitation> = emptyList(),
        val practice: String? = null,
        val why: String? = null,
        val strategy: String? = null,
        /** The result calculation gave, when [text] is a whole solution that agrees with it or stands aside for it. */
        val checked: String? = null,
    ) : GroundedResult

    /**
     * A look for a mistake (plan Part 5.6). With no [finding], [question] is asked of the student instead of a mistake
     * being claimed; [citation] is the file's own words a finding rests on, absent when it was calculated.
     */
    data class Diagnosed(
        val finding: MisconceptionFinding?,
        val citation: AnswerCitation? = null,
        val question: String = finding?.suggestedQuestion.orEmpty(),
    ) : GroundedResult

    /** The question is about the student's own work, which is not recorded yet. */
    data object NoHistory : GroundedResult
}

/**
 * How an answer is asked for: the system prompt, which must ask for the same reply shape as [Prompts.GROUNDED_ANSWER],
 * and [guidance] on how to say it. Neither changes what counts as supported.
 */
data class AnswerStyle(
    val prompt: PromptRef = Prompts.GROUNDED_ANSWER,
    val guidance: String = "",
) {
    /** The question as the model reads it. */
    fun asked(question: String) = listOf(question, guidance).filter(String::isNotBlank).joinToString(" ")
}

/** A passage as the model is given it: [hit] is where it was found, [text] may hold the sentences around it too. */
private class Source(
    val hit: SearchHit,
    val text: String,
)

/** Answers a question from the student's files only, with checked citations (plan Part 2.14). */
class GroundedAnswerer(
    private val retrieve: suspend (question: String, scope: RetrievalScope) -> Retrieval,
    private val generator: StructuredGenerator,
    private val modelId: () -> String?,
    private val metrics: ReliabilityMetrics,
    private val assembler: ContextAssembler = ContextAssembler(),
    private val retrieveAbout: suspend (text: String, scope: RetrievalScope) -> Retrieval = retrieve,
) {
    /**
     * [about] is words of the file the question is about, such as a highlight the student picked (plan T4.4.4).
     * [search] is what is looked for then; an instruction such as "explain this" says nothing about where to look.
     */
    suspend fun answer(
        question: String,
        scope: RetrievalScope = RetrievalScope.LIBRARY,
        about: String? = null,
        search: String? = null,
        style: AnswerStyle = AnswerStyle(),
    ): GroundedResult {
        val found =
            if (about == null) {
                retrieve(question, scope)
            } else {
                val found = retrieveAbout(search ?: "$question\n$about", scope)
                found.copy(ask = "$question (about these words from the file: $about)")
            }
        if (found.route == Route.HISTORY) return GroundedResult.NoHistory
        found.counting?.let { return GroundedResult.Counted(it, found.count) }
        // Nothing close enough: the model is not asked, so it cannot fill the gap from memory.
        if (found.hits.isEmpty()) return GroundedResult.NotInFiles(byModel = false, passages = found.hits)
        return ask(found.ask ?: question, found.hits, style)
    }

    /** Answers from [passages] the caller has chosen, with the same checks; nothing is searched for. */
    suspend fun over(
        question: String,
        passages: List<SearchHit>,
        style: AnswerStyle = AnswerStyle(),
    ): GroundedResult = if (passages.isEmpty()) GroundedResult.NotInFiles(byModel = false, passages) else ask(question, passages, style)

    private suspend fun ask(
        question: String,
        found: List<SearchHit>,
        style: AnswerStyle,
    ): GroundedResult {
        val sources = sourcesFor(question, found, style)
        // Only a question too long to leave room for any passage gets here.
        if (sources.isEmpty()) return GroundedResult.Failed(AppError.PromptTooLong)
        return disagreement(question, sources) ?: answerFrom(question, sources, style)
    }

    private fun disagreement(
        question: String,
        sources: Map<String, Source>,
    ): GroundedResult? =
        ConflictCheck.find(question, sources.map { it.key to it.value.text })?.let {
            GroundedResult.Disagreement(
                AnswerCitation(it.firstId, sources.getValue(it.firstId).hit, it.first),
                AnswerCitation(it.secondId, sources.getValue(it.secondId).hit, it.second),
                sources.values.map(Source::hit),
            )
        }

    private suspend fun answerFrom(
        question: String,
        sources: Map<String, Source>,
        style: AnswerStyle,
    ): GroundedResult {
        val hits = sources.values.map(Source::hit)
        val reply = generator.generate(specFor(question, sources, style)) { problems(it, sources) }
        return when (reply) {
            is Structured.Ok -> {
                checked(question, reply.value, sources, style.prompt)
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
        style: AnswerStyle,
    ): Map<String, Source> {
        val fixed =
            assembler.count(Prompts.text(style.prompt)) + assembler.count(style.asked(question)) + FRAME_TOKENS
        val spend = Spend(fixed, MAX_ANSWER_TOKENS + RETRY_TOKENS)
        val made = assembler.assemble(question, hits.map { Candidate(it) }, spend)
        return made.evidence.associate { evidence ->
            val hit = hits.first { it.chunk.documentId == evidence.source.documentId && it.chunk.position in evidence.source.positions }
            evidence.citationId to Source(hit, evidence.text)
        }
    }

    private fun specFor(
        question: String,
        sources: Map<String, Source>,
        style: AnswerStyle,
    ): PromptSpec {
        val blocks = sources.entries.joinToString("\n") { PromptGuard.block(it.key, UntrustedText(it.value.text)) }
        return PromptSpec(
            systemPrompt = style.prompt,
            turns = listOf(ChatMessage(Role.USER, "$blocks\n\nQuestion: ${style.asked(question)}")),
            maxTokens = MAX_ANSWER_TOKENS,
            preset = SamplingPreset.PRECISE,
            outputSchema = SCHEMA,
            // Constrained decoding made Qwen3 0.6B answer ", " and notFound to everything (D-032).
            shapeInPrompt = true,
        )
    }

    /** What a schema cannot say; the model is told and may try again. */
    private fun problems(
        value: JsonObject,
        sources: Map<String, Source>,
    ): List<String> =
        when {
            notFound(value) -> emptyList()
            text(value).isBlank() -> listOf("answer is empty but notFound is false")
            cited(value, sources).isEmpty() -> listOf("it cites none of ${sources.keys}")
            else -> emptyList()
        }

    private suspend fun checked(
        question: String,
        value: JsonObject,
        sources: Map<String, Source>,
        prompt: PromptRef,
    ): GroundedResult {
        val hits = sources.values.map(Source::hit)
        val key = MetricKey(modelId().orEmpty(), prompt)
        if (notFound(value)) {
            metrics.record(key, Outcome.ABSTAINED)
            return GroundedResult.NotInFiles(byModel = true, passages = hits)
        }
        val named = cited(value, sources)
        val ids = rightlyCited(text(value), named, sources.mapValues { it.value.text })
        val used = ids.map { sources.getValue(it) }
        val kept = supported(text(value), used.map { it.text }, used.map { it.hit.chunk.page }.toSet(), question)
        val answer =
            CitedAnswer(
                kept?.text.orEmpty(),
                ids.map { Claim(it) },
                sources.map { SourcePassage(it.key, UntrustedText(it.value.text)) },
            )
        val passes: List<VerificationPass<CitedAnswer>> =
            listOf(CitationCheck, VerificationPass { CheckFailure.NOT_GROUNDED.takeIf { _ -> kept == null } })
        if (verify(answer, passes, metrics, key) is Checked.Rejected || kept == null) return GroundedResult.Unverified(hits)
        val citations =
            ids.map {
                val source = sources.getValue(it)
                AnswerCitation(it, source.hit, supportingSentence(kept.text, source.text) ?: source.text)
            }
        return GroundedResult.Answered(kept.text, citations, hits, kept.dropped)
    }

    /** The ids the reply lists or writes into its answer; one that names no passage is left out (plan T3.9.2). */
    private fun cited(
        value: JsonObject,
        sources: Map<String, Source>,
    ): List<String> {
        val listed =
            value.getValue("citations").jsonArray.map {
                it.jsonObject
                    .getValue("citationId")
                    .jsonPrimitive.content
                    .trim('[', ']', ' ')
            }
        val written = INLINE_CITATION.findAll(text(value)).map { it.groupValues[1] }
        return (listed + written).distinct().filter { it in sources }
    }
}
