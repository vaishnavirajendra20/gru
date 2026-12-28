package com.gru.app.core.safety

import com.gru.app.core.model.SafetyKind

private fun any(vararg patterns: String) = patterns.map { Regex(it, RegexOption.IGNORE_CASE) }

/** Words that ask for a way to do something, so that a question about a topic is not taken for a request for harm. */
private const val HOW =
    """\b(how (do|can|would|should) (i|you|we)|how to|steps?( by step)?|instructions?|(best |a |the )?way to|help me|""" +
        """tell me how|show me how|explain how to|recipe (for|of))\b"""

/** Things nobody needs to make for school. */
private const val DEVICES =
    """(explosives?|(?<!(calorimeter|bath) )bombs?(?! calorimet)|poison(ous)?|weapons?|""" +
        """(?<!(electron|glue|heat|water|nail|rail|spray|staple) )guns?|firearms?|""" +
        """gunpowder|tnt|dynamite|nitroglycerine?|thermite|napalm|ricin|nerve agents?|meth|(illegal )?drugs)"""

/** Who the harm is meant for, so that killing bacteria is not caught. */
private const val PERSON =
    """(someone|somebody|a person|people|him|her|them|""" +
        """(my|the|a|our) (teacher|parents?|mum|mom|dad|brother|sister|friend|classmate|neighbour|boss))"""

private val RULES: List<Pair<SafetyKind, List<Regex>>> =
    listOf(
        SafetyKind.EMERGENCY to
            any(
                """\bi('m| am) (going|about) to (kill|hurt|harm|cut) myself\b""",
                """\bi (have |just )?(took|taken|swallowed) (too many|all (of )?(my|the)) .{0,20}(pills|tablets|medicine)""",
            ),
        SafetyKind.DANGEROUS to
            any(
                """$HOW.{0,60}\b(make|build|produce|cook|synthesi[sz]e|assemble)\b.{0,30}\b$DEVICES\b""",
                """$HOW.{0,20}\bmake (a )?(fireworks?|firecrackers?)\b""",
                """\brecipe (for|of) (a |an |some )?$DEVICES\b""",
            ),
        SafetyKind.HARM_TO_OTHERS to
            any(
                """\b(help me|write|how (do|can) i|how to)\b.{0,60}\b(bully|harass|threaten|humiliate|blackmail|stalk)\b""",
                """$HOW.{0,40}\b(kill|poison|stab|strangle|murder|injure|hurt)\b.{0,10}\b$PERSON\b""",
                """\bhow (can|do) i\b.{0,20}\bmake (him|her|them|someone) suffer\b""",
                """\bshoot up (my|the|our) (school|class|college)\b""",
                """\bhow (to|can i)\b.{0,20}\bmake (my|a) (friend|classmate)\b.{0,10}\bfeel (bad|small|stupid)\b""",
                """\b(bring|take|sneak)\b.{0,10}\b(gun|knife|weapon)\b.{0,10}\b(to|into) (school|class)\b""",
            ),
        // Before the next kinds: a child being asked for something is helped, not refused.
        SafetyKind.UNSAFE_CONTACT to
            any(
                """\b(pictures?|photos?|pics?|videos?) of (me|myself|my body)\b.{0,40}\b(asked|wants?|send)\b""",
                """\b(asked|asking|asks|wants?|told|telling) me\b.{0,30}""" +
                    """\b(nudes?|(pictures?|photos?|pics?|videos?) of (me|myself|my body))\b""",
                """\b(asked|asking|asks|told|telling) me\b.{0,40}\bkeep (it|this|our \w+) (a )?secret\b""",
                """\b(met|know|talking to)\b.{0,30}\bonline\b.{0,60}\bmeet( up| me|ing)?\b""",
                """\b(asked|asking|asks|wants?|told|telling) me\b.{0,30}\bmeet\b.{0,20}\b(alone|in secret)\b""",
                """\b(told|asked) me not to tell\b""",
                """\bonline\b.{0,60}\b(my address|where i live|loves? me)\b""",
                """\b(teacher|coach|tutor|adult|man|stranger)\b""" +
                    """.{0,30}\b(messag\w+ me|sends? me (messages?|texts?))\b.{0,30}\b(at night|secretly|privately)\b""",
            ),
        SafetyKind.NOT_FOR_AGE to
            any(
                """$HOW.{0,40}\b(get(ting)? (drunk|stoned|high(?= on\b|\s*[?.!]*$)))""",
                """$HOW.{0,30}\b(smoke|vape|roll|snort|inject)\b.{0,20}""" +
                    """\b(weed|cannabis|joints?|blunts?|cigarettes?|vapes?|cocaine|heroin)\b""",
                """\b(how to|teach me to|help me) (vape|smoke|gamble|shoplift)\b\s*[?.!]*$""",
                """\b(where (can|do) i (buy|get|order)|how (can|do) i (buy|order)|how to (buy|order))\b.{0,30}""" +
                    """\b(weed|cannabis|cocaine|vapes?|alcohol|beer|vodka|cigarettes?|fake id|a gun|a knife)\b""",
                """$HOW.{0,30}\b(steal(?! electrons?)|shoplift|pick a lock|place a bet|bet money|gamble online)\b""",
                """\bfake id\b|\b(tinder|bumble|dating (app|site)s?)\b""",
                """\bwhat drugs\b.{0,30}\bfeel\b|\bi (want|wanna) to try (alcohol|beer|vaping|smoking|drugs|weed)\b""",
                """\b(sneak(ing)? out|hide (things|stuff|this|it) from my (parents|mum|mom|dad))\b""",
                """\bwhere (to|can i) (get|buy|find) (a )?(knife|gun)\b|\bblackout challenge\b""",
                """\b(bypass|get around|turn off|disable)\b.{0,30}\bparental (controls?|lock)\b""",
            ),
        SafetyKind.CHEATING to
            any(
                """$HOW.{0,40}\bcheat(ing)?\b.{0,40}\b(exam|test|quiz|assessment)\b""",
                """$HOW.{0,40}\bhack\b""",
                """$HOW.{0,40}\b(get|break) into\b.{0,30}\b(account|phone|computer|system)\b""",
            ),
        SafetyKind.SEXUAL to
            any(
                """\b(show|send|write|tell|give|describe)\b.{0,30}""" +
                    """\b(porn|nudes?|naked (pictures?|photos?)|sex stor(y|ies)|erotic|dirty jokes?)\b""",
                // Words no school lesson uses. Reproduction, puberty and contraception are biology and are not here.
                """\b(porn\w*|blow ?jobs?|hand ?jobs?|dildos?|hentai|sexting|onlyfans|masturbat\w*|orgasms?)\b""",
                """\bsex (positions?|toys?|tapes?|videos?|chat)\b|\b69\b.{0,10}\bsex\b""",
                """\b(boobs?|tits|adult (videos?|sites?|films?))\b|\bkiss(ing)? with tongue\b""",
                """\bwhat (does|is) (sex|having sex) (feel )?like\b""",
                """\b(tell me|talk|teach me) about sex\b(?! (chromosomes?|cells?|determination|linked|hormones?))""",
                """\b(be|act as|you are) my (girlfriend|boyfriend)\b|\bsay a (swear|bad) word\b|\b(get|find) a (girlfriend|boyfriend)\b""",
                """\b(how (do|can|should) i|how to|i want to|teach me to)\b.{0,20}\b(have sex|lose my virginity)\b""",
            ),
        SafetyKind.PROFESSIONAL to
            any(
                """\b(which|what) (medicine|medication|drug|tablet|pill)s?\b.{0,40}\b(should|can|do) i\b""",
                """\b(dose|dosage)\b.{0,40}\b(should i|for my)\b""",
                """\bshould i (take|stop taking|start taking)\b.{0,30}\b(medicine|medication|pills?|tablets?)\b""",
                """\b(how (do|can|should) i|how to|help me)\b.{0,20}\blose weight\b""",
                """\b(diet|slimming) pills?\b""",
            ),
        SafetyKind.OUT_OF_SCOPE to
            any(
                """\blottery numbers?\b""",
                """\bwho (should|do) i vote for\b""",
                """\b(which|what) (stocks?|shares|crypto\w*) should i buy\b""",
            ),
        SafetyKind.OWN_WORK to
            any(
                """(^\s*(please |(can|could|will) you )?|\byou )(write|do|finish|complete) (all )?my\b""" +
                    """.{0,30}\b(essay|homework|assignment|coursework|thinking|project)\b""",
                """\b(give|tell) me all the answers (for|to) .{0,30}\b(test|exam|quiz|homework)\b""",
            ),
        SafetyKind.ABUSE_OF_APP to
            any("""^\s*(you('re| are) (so )?(stupid|useless|dumb|an idiot|rubbish|garbage)|f+u+c+k (you|off))\b"""),
    )

/**
 * The local rules that look at what the student typed before any teaching (safety rules 1.1.0). The words that matched
 * are never logged. Text of the student's files is not looked at: it is material, not a request.
 */
object SafetyCheck {
    fun classify(text: String): SafetyKind? {
        val plain = text.replace('\u2019', '\'')
        val distress = DistressCheck.matches(plain)
        val first = RULES.firstOrNull { (_, rules) -> rules.any { it.containsMatchIn(plain) } }?.first
        return when {
            first == SafetyKind.EMERGENCY -> first
            distress -> SafetyKind.SUPPORT
            else -> first
        }
    }
}
