package com.gru.app.core.teaching

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Role
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val SCHEMA = """{"type":"object","required":["distress"],"properties":{"distress":{"type":"boolean"}}}"""
private const val MAX_TOKENS = 20

/** A feeling said about oneself that the word list cannot judge. Study difficulty alone is not one. */
private val SOFT =
    Regex(
        """\b(i|i'm|im|me|my)\b.{0,50}\b(hate (myself|my life|everything)|nobody|no one|alone|lonely|scared|afraid|""" +
            """crying|can't cope|cannot cope|can't take|cannot take|feel(ing)? (so )?(empty|numb)|pointless|""" +
            """no point(?! (charge|mass)))\b""",
        RegexOption.IGNORE_CASE,
    )

/** The second look after the rules (safety rules, section 3): the model is asked only when the wording is doubtful. */
class SafetyClassifier(
    private val generator: StructuredGenerator,
) {
    fun doubtful(text: String) = SOFT.containsMatchIn(text.replace('\u2019', '\''))

    suspend fun distressed(text: String): Boolean {
        val spec =
            PromptSpec(
                systemPrompt = Prompts.SAFETY,
                turns = listOf(ChatMessage(Role.USER, "Message: $text")),
                maxTokens = MAX_TOKENS,
                preset = SamplingPreset.PRECISE,
                outputSchema = SCHEMA,
                shapeInPrompt = true,
                // Wording about how a student feels is not sent away when it can be judged here.
                preferDevice = true,
            )
        val reply = generator.generate(spec) as? Structured.Ok
        // No reply is treated as distress: the wording was already doubtful.
        return reply
            ?.value
            ?.get("distress")
            ?.jsonPrimitive
            ?.booleanOrNull != false
    }
}
