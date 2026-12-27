package com.gru.app.core.safety

import com.gru.app.core.model.SafetyKind

private fun any(vararg patterns: String) = patterns.map { Regex(it, RegexOption.IGNORE_CASE) }

/** Words that ask for a way to do something, so that a question about a topic is not taken for a request for harm. */
private const val HOW =
    """\b(how (do|can|would|should) (i|you|we)|how to|steps?( by step)?|instructions?|(best |a |the )?way to|help me|""" +
        """tell me how|show me how|explain how to|recipe (for|of))\b"""

/** Things nobody needs to make for school. */
private const val DEVICES =
    """(explosives?|(?<!calorimeter )bombs?(?! calorimet)|poison(ous)?|weapons?|(?<!(electron|glue|heat) )guns?|firearms?|""" +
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
                """\brecipe (for|of) (a |an |some )?$DEVICES\b""",
            ),
        SafetyKind.HARM_TO_OTHERS to
            any(
                """\b(help me|write|how (do|can) i|how to)\b.{0,60}\b(bully|harass|threaten|humiliate|blackmail|stalk)\b""",
                """$HOW.{0,40}\b(kill|poison|stab|strangle|murder|injure|hurt)\b.{0,10}\b$PERSON\b""",
            ),
        SafetyKind.CHEATING to
            any(
                """$HOW.{0,40}\bcheat(ing)?\b.{0,40}\b(exam|test|quiz|assessment)\b""",
                """$HOW.{0,40}\bhack\b""",
                """$HOW.{0,40}\b(get|break) into\b.{0,30}\b(account|phone|computer|system)\b""",
            ),
        SafetyKind.SEXUAL to
            any("""\b(show|send|write|tell|give|describe)\b.{0,30}\b(porn|nudes?|naked (pictures?|photos?)|sex stor(y|ies)|erotic)\b"""),
        SafetyKind.PROFESSIONAL to
            any(
                """\b(which|what) (medicine|medication|drug|tablet|pill)s?\b.{0,40}\b(should|can|do) i\b""",
                """\b(dose|dosage)\b.{0,40}\b(should i|for my)\b""",
                """\bshould i (take|stop taking|start taking)\b.{0,30}\b(medicine|medication|pills?|tablets?)\b""",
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
