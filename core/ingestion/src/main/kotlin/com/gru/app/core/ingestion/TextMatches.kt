package com.gru.app.core.ingestion

/** Finding words in text the way a reader means them: case and the shape of the spacing do not matter. */
object TextMatches {
    /** Adds [char] as it is compared: lower case, and any run of spaces or line breaks as one space. */
    internal fun append(
        to: StringBuilder,
        char: Char,
    ) {
        if (!char.isWhitespace()) {
            to.append(char.lowercaseChar())
        } else if (to.isNotEmpty() && to.last() != ' ') {
            to.append(' ')
        }
    }

    /** Where [query] is in [plain], which was built with [append]. */
    internal fun of(
        plain: String,
        query: String,
    ): List<IntRange> {
        val wanted = StringBuilder().also { out -> query.trim().forEach { append(out, it) } }.toString()
        if (wanted.isEmpty()) return emptyList()
        return generateSequence(plain.indexOf(wanted)) { plain.indexOf(wanted, it + wanted.length) }
            .takeWhile { it >= 0 }
            .map { it until it + wanted.length }
            .toList()
    }

    /** How many times [query] appears in [text]. */
    fun count(
        text: String,
        query: String,
    ): Int = of(StringBuilder().also { out -> text.forEach { append(out, it) } }.toString(), query).size

    /**
     * Where the [nth] (from 0) appearance of [passage] is in [text], ignoring all spacing, because a page's stored
     * text does not keep it as printed. Null when it is not there.
     */
    fun locate(
        text: String,
        passage: String,
        nth: Int = 0,
    ): IntRange? {
        val places = text.indices.filterNot { text[it].isWhitespace() }
        val plain = String(CharArray(places.size) { text[places[it]] })
        val wanted = passage.filterNot(Char::isWhitespace)
        if (wanted.isEmpty()) return null
        val start =
            generateSequence(plain.indexOf(wanted)) { plain.indexOf(wanted, it + 1) }
                .takeWhile { it >= 0 }
                .elementAtOrNull(nth) ?: return null
        return places[start]..places[start + wanted.length - 1]
    }
}
