package com.gru.app.core.memory

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Role
import com.gru.app.core.model.StoredMessage
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Asks the model to fold older messages into the summary so far. */
internal class RollingSummary(
    private val generator: StructuredGenerator,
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
                // The prompt ends with the reply's shape, which this model follows better than a schema.
                shapeInPrompt = true,
            )
        val result =
            generator.generate(spec, maxRetries = 1) { value ->
                // Punctuation, or the "..." of the shape copied back, is not a summary.
                listOfNotNull("summary has no words".takeIf { summaryIn(value).none(Char::isLetter) })
            }
        return (result as? Structured.Ok)?.let { summaryIn(it.value) }
    }

    private fun summaryIn(value: JsonObject): String =
        value
            .getValue("summary")
            .jsonPrimitive.content
            .trim()

    companion object {
        const val SUMMARY_TOKENS = 200
        private const val SCHEMA =
            """{"type":"object","properties":{"summary":{"type":"string","maxLength":900}},""" +
                """"required":["summary"],"additionalProperties":false}"""

        fun speaker(role: Role) = if (role == Role.USER) "Student" else "Tutor"
    }
}
