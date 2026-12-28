package com.gru.app.ai.cloud

import com.gru.app.core.model.AppError
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.Role
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.net.HttpURLConnection

/** One line of a streamed reply, in the words of neither company. */
internal data class Piece(
    val text: String? = null,
    val reason: CompletionReason? = null,
    val end: Boolean = false,
    val error: AppError? = null,
)

/**
 * The two wire formats (read 2026-12-28). No sampling settings are sent: current models of both companies reject
 * them.
 */
internal object Wire {
    /** Room for a model's hidden reasoning, which counts against the reply's limit at both companies. */
    private const val REASONING_ROOM = 3000
    private const val TOO_MANY_REQUESTS = 429

    private val STATUS_ERRORS =
        mapOf(
            HttpURLConnection.HTTP_UNAUTHORIZED to AppError.CloudKeyRefused,
            HttpURLConnection.HTTP_FORBIDDEN to AppError.CloudKeyRefused,
            HttpURLConnection.HTTP_PAYMENT_REQUIRED to AppError.CloudLimit,
            TOO_MANY_REQUESTS to AppError.CloudLimit,
            HttpURLConnection.HTTP_BAD_REQUEST to AppError.CloudModelRefused,
            HttpURLConnection.HTTP_NOT_FOUND to AppError.CloudModelRefused,
        )

    private val NOT_CHAT =
        listOf("embedding", "whisper", "tts", "dall-e", "image", "audio", "moderation", "realtime", "transcribe", "sora")

    fun headers(
        provider: CloudProvider,
        key: String,
    ): Map<String, String> =
        when (provider) {
            CloudProvider.ANTHROPIC -> mapOf("x-api-key" to key, "anthropic-version" to "2026-10-21")
            CloudProvider.OPENAI -> mapOf("Authorization" to "Bearer $key")
        }

    fun chatPath(provider: CloudProvider) =
        when (provider) {
            CloudProvider.ANTHROPIC -> "/v1/messages"
            CloudProvider.OPENAI -> "/v1/chat/completions"
        }

    fun modelsPath(provider: CloudProvider) =
        when (provider) {
            CloudProvider.ANTHROPIC -> "/v1/models?limit=1000"
            CloudProvider.OPENAI -> "/v1/models"
        }

    fun body(
        provider: CloudProvider,
        model: String,
        request: GenerationRequest,
    ): String =
        buildJsonObject {
            put("model", model)
            put("stream", true)
            val system = request.messages.filter { it.role == Role.SYSTEM }.joinToString("\n\n") { it.text }
            // Turns must alternate and start with the user.
            val turns = mutableListOf<Pair<Role, String>>()
            request.messages.filter { it.role != Role.SYSTEM }.forEach {
                val last = turns.lastOrNull()
                when {
                    last?.first == it.role -> turns[turns.lastIndex] = it.role to "${last.second}\n\n${it.text}"
                    turns.isNotEmpty() || it.role == Role.USER -> turns += it.role to it.text
                }
            }
            val messages =
                buildJsonArray {
                    if (provider == CloudProvider.OPENAI && system.isNotEmpty()) {
                        addJsonObject {
                            put("role", "system")
                            put("content", system)
                        }
                    }
                    turns.forEach { (role, text) ->
                        addJsonObject {
                            put("role", role.name.lowercase())
                            put("content", text)
                        }
                    }
                }
            put("messages", messages)
            when (provider) {
                CloudProvider.ANTHROPIC -> {
                    if (system.isNotEmpty()) put("system", system)
                    put("max_tokens", request.maxTokens + REASONING_ROOM)
                }

                CloudProvider.OPENAI -> {
                    put("max_completion_tokens", request.maxTokens + REASONING_ROOM)
                }
            }
        }.toString()

    fun piece(
        provider: CloudProvider,
        line: String,
    ): Piece? {
        if (!line.startsWith("data:")) return null
        val data = line.removePrefix("data:").trim()
        if (data == "[DONE]") return Piece(end = true)
        val json = parse(data)
        return when {
            json == null || json["error"] is JsonObject -> Piece(error = AppError.CloudUnavailable)
            provider == CloudProvider.ANTHROPIC -> anthropic(json)
            else -> openAi(json)
        }
    }

    private fun anthropic(json: JsonObject): Piece? {
        val delta = json["delta"] as? JsonObject
        return when (json.string("type")) {
            "content_block_delta" -> delta?.string("text")?.let { Piece(text = it) }
            "message_delta" -> delta?.string("stop_reason")?.let { Piece(reason = reason(it)) }
            "message_stop" -> Piece(end = true)
            else -> null
        }
    }

    private fun openAi(json: JsonObject): Piece? {
        val choice = (json["choices"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val text = (choice["delta"] as? JsonObject)?.string("content")?.takeIf { it.isNotEmpty() }
        val reason = choice.string("finish_reason")?.let(::reason)
        return if (text == null && reason == null) null else Piece(text, reason)
    }

    private fun reason(name: String) =
        if (name == "max_tokens" || name == "length") CompletionReason.MAX_TOKENS else CompletionReason.END_OF_TEXT

    /** Null when the reply is not a model list. */
    fun models(
        provider: CloudProvider,
        reply: String,
    ): List<String>? {
        val data = parse(reply)?.get("data") as? JsonArray ?: return null
        val models = data.filterIsInstance<JsonObject>()
        return when (provider) {
            // Already newest first.
            CloudProvider.ANTHROPIC -> {
                models.mapNotNull { it.string("id") }
            }

            CloudProvider.OPENAI -> {
                models
                    .sortedByDescending { it.string("created")?.toLongOrNull() ?: 0 }
                    .mapNotNull { it.string("id") }
                    .filter { id -> NOT_CHAT.none { it in id } }
            }
        }
    }

    fun errorFor(status: Int): AppError = STATUS_ERRORS[status] ?: AppError.CloudUnavailable

    private fun parse(text: String): JsonObject? =
        try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }

    private fun JsonObject.string(name: String): String? {
        val value: JsonElement? = this[name]
        return (value as? JsonPrimitive)?.contentOrNull
    }
}
