package com.gru.app.core.backup

import java.util.Base64

/** Preference values as lines of text: a type, a name and the value, the last two in Base64. */
internal object SettingsCodec {
    fun write(values: Map<String, *>): String =
        values.entries
            .sortedBy { it.key }
            .mapNotNull { (key, value) ->
                when (value) {
                    is String -> "s" to value
                    is Boolean -> "b" to value.toString()
                    is Int -> "i" to value.toString()
                    is Long -> "l" to value.toString()
                    is Float -> "f" to value.toString()
                    else -> null
                }?.let { (type, text) -> "$type ${encode(key)} ${encode(text)}" }
            }.joinToString("\n")

    fun read(text: String): Map<String, Any> =
        text
            .lines()
            .mapNotNull { line ->
                val parts = line.split(' ')
                if (parts.size != PARTS) return@mapNotNull null
                val value = decode(parts[2])
                val typed: Any? =
                    when (parts[0]) {
                        "s" -> value
                        "b" -> value.toBooleanStrictOrNull()
                        "i" -> value.toIntOrNull()
                        "l" -> value.toLongOrNull()
                        "f" -> value.toFloatOrNull()
                        else -> null
                    }
                typed?.let { decode(parts[1]) to it }
            }.toMap()

    private fun encode(text: String) = Base64.getEncoder().encodeToString(text.toByteArray())

    private fun decode(text: String) = String(Base64.getDecoder().decode(text))

    private const val PARTS = 3
}
