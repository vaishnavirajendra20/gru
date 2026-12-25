package com.gru.app.ai.math

private const val SPECIAL = 5
private const val BYTES = 256

// The byte-level tokenizer writes every byte as one visible character: printable ones as themselves, the rest from 256.
private val BYTE_OF: Map<Char, Byte> =
    buildMap {
        val printable = ('!'.code..'~'.code) + ('¡'.code..'¬'.code) + ('®'.code..'ÿ'.code)
        printable.forEach { put(it.toChar(), it.toByte()) }
        (0 until BYTES).filterNot { it in printable }.forEachIndexed { index, byte -> put((BYTES + index).toChar(), byte.toByte()) }
    }

private val SPACING = Regex("""\\[!,;:]""")
private val SPACES = Regex("""\s+""")

/** Turns the model's token ids into LaTeX; [tokens] is its vocabulary in id order. */
class FormulaTokens(
    private val tokens: List<String>,
) {
    fun latex(ids: List<Int>): String {
        val bytes =
            ids
                .filter { it >= SPECIAL && it < tokens.size }
                .flatMap { id -> tokens[id].mapNotNull(BYTE_OF::get) }
                .toByteArray()
        // Fine spacing commands change how it looks, not what it says.
        return bytes
            .decodeToString()
            .replace(SPACING, " ")
            .replace(SPACES, " ")
            .trim()
    }
}
