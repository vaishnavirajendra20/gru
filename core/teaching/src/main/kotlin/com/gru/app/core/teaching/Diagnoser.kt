package com.gru.app.core.teaching

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.ErrorType
import com.gru.app.core.model.MisconceptionFinding
import com.gru.app.core.model.Role
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.AnswerCitation
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive

/** A finding of the model is stated only from this confidence; below it the student is asked (plan T5.6.3). */
private const val SURE = 0.75f
private const val SOURCES = 2
private const val MAX_TOKENS = 200

private const val SCHEMA = """{"type":"object","required":["correct"],"properties":{"correct":{"type":"boolean"},
"type":{"type":"string"},"location":{"type":"string"},"evidence":{"type":"string"},"question":{"type":"string"},
"confidence":{"type":"number"}}}"""

private const val ASK_BACK = "What makes you think so? Point to the line of your file you are relying on."

/** What the model made of a statement. */
sealed interface Diagnosis {
    /** [finding] quotes the student and the file, and [source] is where. */
    data class Found(
        val finding: MisconceptionFinding,
        val source: AnswerCitation,
    ) : Diagnosis

    /** Something may be wrong, but not surely enough to say so. */
    data class Unsure(
        val question: String,
    ) : Diagnosis

    data object NothingWrong : Diagnosis
}

/** Where findings are put on record (plan T5.6.4). [calculated] when calculation showed it, not the model. */
fun interface MisconceptionRecorder {
    suspend fun record(
        documentId: String,
        finding: MisconceptionFinding,
        calculated: Boolean,
    )
}

private fun JsonObject.string(name: String) = (this[name] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty().trim()

private fun bare(text: String) = text.lowercase().filter(Char::isLetterOrDigit)

/** Asks the model whether a statement goes against the student's files, and believes only what can be checked. */
class Diagnoser(
    private val generator: StructuredGenerator,
) {
    suspend fun diagnose(
        statement: String,
        passages: List<SearchHit>,
    ): Diagnosis {
        val sources = passages.take(SOURCES).withIndex().associate { (i, hit) -> "C${i + 1}" to hit }
        if (sources.isEmpty()) return Diagnosis.NothingWrong
        val blocks = sources.entries.joinToString("\n") { PromptGuard.block(it.key, UntrustedText(it.value.chunk.text)) }
        val spec =
            PromptSpec(
                systemPrompt = Prompts.DIAGNOSE,
                turns = listOf(ChatMessage(Role.USER, "$blocks\n\nStatement: $statement")),
                maxTokens = MAX_TOKENS,
                preset = SamplingPreset.PRECISE,
                outputSchema = SCHEMA,
                shapeInPrompt = true,
            )
        val reply = generator.generate(spec) as? Structured.Ok ?: return Diagnosis.Unsure(ASK_BACK)
        return read(reply.value, statement, sources)
    }

    private fun read(
        value: JsonObject,
        statement: String,
        sources: Map<String, SearchHit>,
    ): Diagnosis {
        if (value.getValue("correct").jsonPrimitive.booleanOrNull != false) return Diagnosis.NothingWrong
        val location = value.string("location")
        val evidence = value.string("evidence")
        val question = value.string("question").takeIf { it.endsWith("?") } ?: ASK_BACK
        val type = ErrorType.entries.firstOrNull { it.name.equals(value.string("type"), ignoreCase = true) }
        val confidence = (value["confidence"] as? kotlinx.serialization.json.JsonPrimitive)?.floatOrNull?.coerceIn(0f, 1f) ?: 0f
        val source = sources.entries.firstOrNull { bare(evidence) in bare(it.value.chunk.text) }
        val quoted = bare(location).isNotEmpty() && bare(location) in bare(statement)
        // A "mistake" that is word for word in the file is the model's mistake.
        val inFile = sources.values.any { bare(location) in bare(it.chunk.text) }
        val checked = quoted && !inFile && bare(evidence).isNotEmpty() && confidence >= SURE
        return if (checked && type != null && source != null) {
            val finding = MisconceptionFinding(location, type, confidence, evidence, question)
            Diagnosis.Found(finding, AnswerCitation(source.key, source.value, evidence))
        } else {
            Diagnosis.Unsure(question)
        }
    }
}
