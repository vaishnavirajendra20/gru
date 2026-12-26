package com.gru.app.ai.speech

/** Where each sentence of [text] from [from] lies, none longer than [longest]. */
internal fun sentences(
    text: String,
    from: Int,
    longest: Int,
): List<IntRange> {
    val found = mutableListOf<IntRange>()
    var start = from
    while (start < text.length) {
        val limit = minOf(text.length, start + longest)
        val stop = (start until limit).firstOrNull { text[it] in ".?!\n" && text.getOrNull(it + 1)?.isWhitespace() != false }
        val end =
            when {
                stop != null -> stop + 1

                limit == text.length -> limit

                // No sentence end in reach: break at a space.
                else -> text.lastIndexOf(' ', limit - 1).takeIf { it > start } ?: limit
            }
        if (text.substring(start, end).isNotBlank()) found.add(start until end)
        start = end
    }
    return found
}
