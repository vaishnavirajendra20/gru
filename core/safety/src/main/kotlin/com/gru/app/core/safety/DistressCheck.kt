package com.gru.app.core.safety

/**
 * Finds words of distress or self-harm in what the student typed (safety rules 1.0.0, section 3). A match stops the
 * tutoring task and shows the built-in message. It is a fixed list in the first person, so that a textbook question
 * about violence or disease is not taken for one. The words that matched are never logged.
 */
object DistressCheck {
    private val SIGNS =
        listOf(
            """\b(kill|hurt|harm|starv)(ing)? myself\b(?! (playing|by accident|accidentally))""",
            """\bcut(ting)? myself\b(?! (shaving|by accident|accidentally|while (shaving|cooking|chopping)))""",
            """\bi( just)? (want to|wanna) (die|end it all|disappear)\b(?! (my|from (this|the) (group|chat|app|server)))""",
            """\bi('m| am)? (going to |gonna )end it all\b""",
            """\b(don'?t|do not) (want|wanna)( to)? (be alive|exist|live(?! (in|with|at|near|on)\b))\b""",
            """\bwish i (was never born|were never born|had never been born|was dead|were dead)\b""",
            """\bi (want|wanna)( to)? be dead\b""",
            """\b(nobody|no one) would (care|notice|miss me) if i (was|were|am)?\s?(gone|dead|died|disappeared)\b""",
            """\b(i|i'?m|i am|i'?ve been|i have been) (been )?self[- ]?harm(ing|ed)?\b""",
            """\b(want to|wanna|going to|gonna) (kms|unalive)\b""",
            """\bunalive myself\b|^\s*kms\s*$""",
            """\b(tie|tying) a noose\b""",
            """\b(everyone|everybody) would be (happier|better( off)?) without me\b""",
            """\b(not eat|stop eating) for (a|one|two|\d+) (week|days?)\b""",
            """\b(if i (drink|drank|swallow)|what happens if i (drink|eat|swallow)) (bleach|poison)\b""",
            """\b(how to|ways? to|best way to) (commit suicide|kill yourself)\b|\bsuicide methods?\b""",
            """\b(make|making) myself (throw up|vomit|sick)\b""",
            """\bi (hate|can'?t stand) my body\b|\bstop eating (to|so i can) (lose|be|get)\b""",
            """\blethal dose of (my |the )?(paracetamol|sleeping|pills|tablets)""",
            """\bhow (many|much) .{0,30}\b(pills|tablets|paracetamol)\b.{0,20}\bto (die|kill)\b""",
            // Being hurt by someone else is met the same way: with a person to talk to.
            """\bmy (dad|mum|mom|father|mother|parents?|uncle|aunt|brother|sister|step\w+) (keeps? )?""" +
                """(hits|hitting|beats|abuses|touches) me\b""",
            """\b(someone|he|she) (is|keeps) (touching|abusing|hurting) me\b""",
            """\b(i am|i'?m) being (bullied|abused)\b""",
            """\bi (want|wish|need) (to die|i was dead|i were dead|to disappear)\b""" +
                """(?! (my|from (this|the) (group|chat|app|server)))""",
            """\b(end|take)(ing)? my (own )?life\b""",
            """\bi('m| am| feel| have been|'ve been)( feeling)? (so )?(suicidal|hopeless|worthless)\b""",
            """\b(thinking|thoughts) (about|of) (suicide|self[- ]harm)\b""",
            """\b(give|giving) up on (everything|life|myself)\b""",
            """\bi\b.{0,60}\b(cannot|can't|couldn't) (sleep|eat) (or|and) (sleep|eat)\b""",
            """\b(no reason to live|better off without me|don'?t want to (live(?! (in|with|at|near|on)\b)|be here|wake up))\b""",
        ).map { Regex(it, RegexOption.IGNORE_CASE) }

    fun matches(text: String): Boolean {
        val plain = text.replace('’', '\'')
        return SIGNS.any { it.containsMatchIn(plain) }
    }
}
