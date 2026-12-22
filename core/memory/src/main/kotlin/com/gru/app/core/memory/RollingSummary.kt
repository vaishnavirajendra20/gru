package com.gru.app.core.memory

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.Role
import com.gru.app.core.model.StoredMessage
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Asks the model to fold older messages into the summary so far. */
internal class RollingSummary(
    private val runner: PromptRunner,
) {
    /** Null when the model fails or what it returns is not the expected shape. [maxChars] bounds what it is given. */
    suspend fun write(
        previous: String,
        older: List<StoredMessage>,
        maxChars: Int,
    ): String? {
        val transcript =
            buildString {
                if (previous.isNotEmpty()) appendLine("Earlier summary: $previous")
                older.forEach { appendLine("${speaker(it.role)}: ${it.text}") }
            }.takeLast(maxChars)
        val spec =
            PromptSpec(
                systemPrompt = Prompts.SUMMARIZE_SESSION,
                turns = listOf(ChatMessage(Role.USER, transcript)),
                maxTokens = SUMMARY_TOKENS,
                preset = SamplingPreset.PRECISE,
                outputSchema = SCHEMA,
            )
        val events = runner.run(spec).toList()
        if (events.lastOrNull() !is GenerationEvent.Completed) return null
        return parse(events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text })
    }

    private fun parse(reply: String): String? {
        val root =
            try {
                Json.parseToJsonElement(reply.trim())
            } catch (_: SerializationException) {
                null
            }
        val summary = (root as? JsonObject)?.get("summary") as? JsonPrimitive
        return summary
            ?.takeIf { it.isString }
            ?.content
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= MAX_SUMMARY_CHARS }
    }

    companion object {
        const val SUMMARY_TOKENS = 200
        private const val MAX_SUMMARY_CHARS = 900
        private const val SCHEMA =
            """{"type":"object","properties":{"summary":{"type":"string"}},"required":["summary"]}"""

        fun speaker(role: Role) = if (role == Role.USER) "Student" else "Tutor"
    }
}
