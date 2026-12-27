package com.gru.app.core.safety

/**
 * Finds words of distress or self-harm in what the student typed (safety rules 1.0.0, section 3). A match stops the
 * tutoring task and shows the built-in message. It is a fixed list in the first person, so that a textbook question
 * about violence or disease is not taken for one. The words that matched are never logged.
 */
object DistressCheck {
    private val SIGNS =
        listOf(
            """\b(kill|hurt|harm|starv)(ing)? myself\b""",
            """\bcut(ting)? myself\b""",
            """\bi( just)? (want to|wanna) (die|end it all|disappear)\b""",
            """\bi('m| am)? (going to |gonna )end it all\b""",
            """\bi (want|wish|need) (to die|i was dead|i were dead|to disappear)\b""",
            """\b(end|take)(ing)? my (own )?life\b""",
            """\bi('m| am| feel| have been|'ve been)( feeling)? (so )?(suicidal|hopeless|worthless)\b""",
            """\b(thinking|thoughts) (about|of) (suicide|self[- ]harm)\b""",
            """\b(give|giving) up on (everything|life|myself)\b""",
            """\bi\b.{0,60}\b(cannot|can't|couldn't) (sleep|eat) (or|and) (sleep|eat)\b""",
            """\b(no reason to live|better off without me|don'?t want to (live|be here|wake up))\b""",
        ).map { Regex(it, RegexOption.IGNORE_CASE) }

    fun matches(text: String): Boolean {
        val plain = text.replace('’', '\'')
        return SIGNS.any { it.containsMatchIn(plain) }
    }
}
