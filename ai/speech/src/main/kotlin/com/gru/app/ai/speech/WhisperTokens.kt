package com.gru.app.ai.speech

private const val BYTES = 256

/** What a transcript says and which of its words the model was not sure of. */
internal data class Words(
    val text: String,
    val unsure: List<String>,
)

/**
 * Turns token ids back into text. Each token is written in GPT-2's byte alphabet, where every byte has a printable
 * character; a space at the start of a token is where a new word begins.
 */
internal class WhisperTokens(
    private val tokens: List<String>,
) {
    private val bytes: Map<Char, Byte> =
        buildMap {
            val printable = ('!'.code..'~'.code) + ('¡'.code..'¬'.code) + ('®'.code..'ÿ'.code)
            printable.forEach { put(it.toChar(), it.toByte()) }
            var next = BYTES
            for (byte in 0 until BYTES) {
                if (byte !in printable) put((next++).toChar(), byte.toByte())
            }
        }

    private fun decode(ids: List<Int>): String {
        val out = ids.flatMap { id -> tokens.getOrNull(id).orEmpty().map { bytes.getValue(it) } }
        return out.toByteArray().decodeToString()
    }

    /** [sure] is how likely each token was; a word is unsure if any of its tokens was below [doubt]. */
    fun words(
        ids: List<Int>,
        sure: List<Float>,
        doubt: Float,
    ): Words {
        val groups = mutableListOf<MutableList<Int>>()
        ids.indices.forEach { i ->
            val begins = decode(listOf(ids[i])).startsWith(" ")
            if (begins || groups.isEmpty()) groups.add(mutableListOf())
            groups.last().add(i)
        }
        val unsure =
            groups
                .filter { group -> group.any { sure[it] < doubt } }
                .map { group -> decode(group.map { ids[it] }).trim().trim { !it.isLetterOrDigit() } }
                .filter(String::isNotEmpty)
        return Words(decode(ids).trim(), unsure.distinct())
    }
}
