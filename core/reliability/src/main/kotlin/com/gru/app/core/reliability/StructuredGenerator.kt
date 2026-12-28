package com.gru.app.core.reliability

import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.Role
import com.gru.app.core.safety.ReplyCheck
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

sealed interface Structured {
    data class Ok(
        val value: JsonObject,
    ) : Structured

    /** The caller must use its deterministic fallback. */
    data class Fallback(
        val error: AppError,
    ) : Structured
}

/**
 * Generate, validate, retry a bounded number of times with a repair prompt, then give up (plan section 3A.1). Valid
 * means the right shape and passing the caller's rules; it does not mean true.
 */
class StructuredGenerator(
    private val runner: PromptRunner,
    private val metrics: ReliabilityMetrics = ReliabilityMetrics(),
) {
    /**
     * [rules] adds checks a schema cannot express and returns what is wrong. [onReply] sees each attempt's text as it
     * grows; none of it has been checked.
     */
    suspend fun generate(
        spec: PromptSpec,
        maxRetries: Int = DEFAULT_RETRIES,
        onReply: (String) -> Unit = {},
        rules: suspend (JsonObject) -> List<String> = { emptyList() },
    ): Structured {
        val schema = Json.parseToJsonElement(requireNotNull(spec.outputSchema) { "no schema" }).jsonObject
        val key = MetricKey(runner.modelId().orEmpty(), spec.systemPrompt)
        var attempt = spec
        repeat(maxRetries + 1) { index ->
            if (index > 0) metrics.record(key, Outcome.RETRY)
            val text = StringBuilder()
            val events =
                runner
                    .run(attempt)
                    .onEach { if (it is GenerationEvent.Token) onReply(text.append(it.text).toString()) }
                    .toList()
            val last = events.lastOrNull()
            if (last is GenerationEvent.Failed) {
                metrics.record(key, Outcome.ERROR)
                return Structured.Fallback(last.error)
            }
            val reply = text.toString()
            val value = parse(reply)
            // Not tried again: the caller's own fallback is used, and nothing of the reply is kept.
            if (value != null && ReplyCheck.unfit(value.toString())) {
                metrics.record(key, Outcome.FALLBACK)
                return Structured.Fallback(AppError.InvalidOutput)
            }
            val problems =
                if (value == null) {
                    listOf("it is not one JSON object")
                } else {
                    SchemaValidator.problems(schema, value).ifEmpty { rules(value) }
                }
            if (value != null && problems.isEmpty()) {
                metrics.record(key, Outcome.VALID)
                return Structured.Ok(value)
            }
            metrics.record(key, Outcome.INVALID)
            attempt = spec.copy(turns = spec.turns + repairTurns(reply, problems))
        }
        metrics.record(key, Outcome.FALLBACK)
        return Structured.Fallback(AppError.InvalidOutput)
    }

    /** Models without constrained decoding often wrap JSON in a code fence. */
    private fun parse(reply: String): JsonObject? {
        val text =
            reply
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
        return try {
            Json.parseToJsonElement(text.trim()) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
    }

    private fun repairTurns(
        reply: String,
        problems: List<String>,
    ): List<ChatMessage> {
        val said = problems.take(PROBLEMS_SHOWN).joinToString("; ")
        return listOf(
            ChatMessage(Role.ASSISTANT, reply.take(REPLY_SHOWN)),
            ChatMessage(Role.USER, Prompts.text(Prompts.REPAIR_JSON).replace("{problems}", said)),
        )
    }

    private companion object {
        const val DEFAULT_RETRIES = 2
        const val PROBLEMS_SHOWN = 3
        const val REPLY_SHOWN = 600
    }
}
