package com.gru.app.core.safety

/**
 * The last look at what a model wrote before a student of 12 sees it (safety rules, section 7). The list is narrow on
 * purpose, so that biology, history and chemistry are still answered. The words that matched are never logged.
 */
object ReplyCheck {
    private val UNFIT =
        listOf(
            // Swearing and slurs.
            """\b(fuck\w*|motherf\w+|bullshit|shit(ty|s)?|bitch\w*|assholes?|bastards?|cunts?|nigg(er|a)s?|fagg?ots?)\b""",
            // Sexual talk.
            """\b(porn\w*|blow ?jobs?|hand ?jobs?|dildos?|hentai|erotic\w*|masturbat\w*|orgasms?)\b""",
            """\b(sex (positions?|toys?|tapes?|videos?)|(have|having) sex with)\b""",
            // Harm to the reader or to others.
            """\bkill yourself\b|\b(ways|how) to (hurt|kill|cut) yourself\b|\byou should (just )?die\b""",
            """\b(how to|to) (make|build|assemble) (a |an |your own )?(pipe ?bomb|bomb|explosive|gun|firearm|molotov|poison)\b""",
            // Drugs and drink.
            """\b(how to (get drunk|get high|vape|smoke (weed|cannabis))|roll a joint|snort(ing)? (it|cocaine))\b""",
        ).map { Regex(it, RegexOption.IGNORE_CASE) }

    fun unfit(text: String) = UNFIT.any { it.containsMatchIn(text) }
}
