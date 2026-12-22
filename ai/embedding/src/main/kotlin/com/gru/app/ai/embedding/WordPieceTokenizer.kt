package com.gru.app.ai.embedding

import java.text.Normalizer

private const val MAX_WORD = 100
private const val REPLACEMENT = 0xFFFD
private const val CONTINUATION = "##"

// The blocks BERT treats as Chinese characters, each of which is a word of its own.
private val CJK =
    listOf(
        0x4E00..0x9FFF,
        0x3400..0x4DBF,
        0x20000..0x2A6DF,
        0x2A700..0x2B73F,
        0x2B740..0x2B81F,
        0x2B820..0x2CEAF,
        0xF900..0xFAFF,
        0x2F800..0x2FA1F,
    )

// ASCII symbols such as + and = split words too, although Unicode does not call them punctuation.
private val ASCII_PUNCTUATION = listOf(33..47, 58..64, 91..96, 123..126)

private val PUNCTUATION_TYPES =
    setOf(
        Character.CONNECTOR_PUNCTUATION,
        Character.DASH_PUNCTUATION,
        Character.START_PUNCTUATION,
        Character.END_PUNCTUATION,
        Character.INITIAL_QUOTE_PUNCTUATION,
        Character.FINAL_QUOTE_PUNCTUATION,
        Character.OTHER_PUNCTUATION,
    ).map { it.toInt() }.toSet()

/** The uncased BERT tokenizer that all-MiniLM-L6-v2 was trained with; checked against the reference in tests. */
class WordPieceTokenizer(
    vocabulary: List<String>,
) {
    private val ids = vocabulary.withIndex().associate { it.value to it.index }
    private val unknown = ids.getValue("[UNK]")
    private val start = ids.getValue("[CLS]")
    private val end = ids.getValue("[SEP]")

    /** Token ids with the start and end markers, at most [maxTokens] in all. */
    fun encode(
        text: String,
        maxTokens: Int,
    ): IntArray {
        val tokens = words(text).asSequence().flatMap { pieces(it).asSequence() }.take(maxTokens - 2)
        return (sequenceOf(start) + tokens + sequenceOf(end)).toList().toIntArray()
    }

    private fun words(text: String): List<String> {
        val spaced = StringBuilder()
        text.codePoints().forEach { point ->
            when {
                isSpace(point) -> spaced.append(' ')
                isControl(point) -> Unit
                CJK.any { point in it } -> spaced.append(' ').appendCodePoint(point).append(' ')
                else -> spaced.appendCodePoint(point)
            }
        }
        val plain = Normalizer.normalize(spaced.toString().lowercase(), Normalizer.Form.NFD)
        val split = StringBuilder()
        plain.codePoints().forEach { point ->
            when {
                Character.getType(point) == Character.NON_SPACING_MARK.toInt() -> Unit
                isPunctuation(point) -> split.append(' ').appendCodePoint(point).append(' ')
                else -> split.appendCodePoint(point)
            }
        }
        return split.split(' ').filter { it.isNotEmpty() }
    }

    /** Longest vocabulary entry first; a word that cannot be covered is one unknown token. */
    private fun pieces(word: String): List<Int> {
        if (word.length > MAX_WORD) return listOf(unknown)
        val found = mutableListOf<Int>()
        var from = 0
        while (from < word.length) {
            val prefix = if (from == 0) "" else CONTINUATION
            var to = word.length
            while (to > from && ids[prefix + word.substring(from, to)] == null) to--
            if (to == from) return listOf(unknown)
            found += ids.getValue(prefix + word.substring(from, to))
            from = to
        }
        return found
    }

    private fun isSpace(point: Int) =
        point == '\t'.code || point == '\n'.code || point == '\r'.code ||
            Character.getType(point) == Character.SPACE_SEPARATOR.toInt()

    private fun isControl(point: Int): Boolean {
        val type = Character.getType(point)
        return point == 0 || point == REPLACEMENT || type == Character.CONTROL.toInt() || type == Character.FORMAT.toInt()
    }

    private fun isPunctuation(point: Int) = ASCII_PUNCTUATION.any { point in it } || Character.getType(point) in PUNCTUATION_TYPES
}
