package com.gru.app.core.memory

import com.gru.app.core.model.MemoryCandidate
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.Provenance

/** What one message says that should be remembered. [onlyThat] when the message asks for nothing else. */
data class Heard(
    val candidates: List<MemoryCandidate>,
    val onlyThat: Boolean,
)

private const val SPARE_WORDS = 3

private fun rule(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

private const val SAYS = """(i (prefer|like|want|need|would rather)( to)?( (have|get|see))?)"""
private const val ALWAYS = """(always|from now on|in future),?"""

/**
 * Finds standing statements of the student, by rules (plan T5.9.3). A one-off request such as "explain this simply" is
 * not one, and nothing is guessed.
 */
object PreferenceExtractor {
    const val HINTS = "hints"
    const val FIRST = "hints first"
    const val STRAIGHT = "answers straight away"
    const val DEPTH = "depth"
    const val SIMPLE = "simple"
    const val DETAILED = "detailed"
    const val EXAMPLES = "examples"
    const val REAL_LIFE = "real-life examples"
    const val WORKED = "worked examples"
    const val DIAGRAMS = "diagrams"
    const val WANTED = "diagrams where they help"
    const val NOTATION = "notation"

    private val PREFERENCES =
        listOf(
            Triple(HINTS, FIRST, rule("""\b($SAYS hints( first)?|$ALWAYS give me hints( first)?|give me hints first)\b""")),
            Triple(HINTS, FIRST, rule("""\b(do not|don't) (give|tell) me the (answer|solution) (straight away|first|immediately)\b""")),
            Triple(
                HINTS,
                STRAIGHT,
                rule("""\b($SAYS (the )?(full )?(answer|solution)s? (first|straight away|immediately|directly)|$ALWAYS no hints)\b"""),
            ),
            Triple(
                DEPTH,
                SIMPLE,
                rule(
                    """\b($SAYS (simple|simpler|easy) (explanations?|words|language)|""" +
                        """$ALWAYS (explain|keep) (things |it )?(simply|simple))\b""",
                ),
            ),
            Triple(
                DEPTH,
                DETAILED,
                rule("""\b($SAYS (more )?(detailed|in-depth) (explanations?|answers?)|$ALWAYS explain (things |it )?in detail)\b"""),
            ),
            Triple(
                EXAMPLES,
                REAL_LIFE,
                rule(
                    """\b($SAYS (real[- ]life|real[- ]world|everyday) examples|$ALWAYS (use|give me) (real[- ]life|everyday) examples)\b""",
                ),
            ),
            Triple(EXAMPLES, WORKED, rule("""\b($SAYS worked examples|$ALWAYS (use|give me) worked examples)\b""")),
            Triple(DIAGRAMS, WANTED, rule("""\b($SAYS (diagrams|pictures|a diagram)|$ALWAYS (use|draw|show me) (a )?diagrams?)\b""")),
        )

    private val NOTATION_SAID = rule("""\b(i (use|write)|$ALWAYS use) ([a-z0-9 -]{2,30}?) notation\b""")

    private val GOAL = rule("""\b(my ([a-z]+ )?(exam|test) is (on|in|next) [^.?!,]{2,30}|i am (preparing|studying) for [^.?!,]{2,40})""")

    fun hear(text: String): Heard? {
        val plain = text.replace('\u2019', '\'').trim()
        var rest = plain
        val found =
            buildList {
                for ((key, value, pattern) in PREFERENCES) {
                    val match = pattern.find(plain) ?: continue
                    add(said(MemoryCategory.PREFERENCE, key, value, match.value))
                    rest = rest.replace(match.value, " ")
                }
                NOTATION_SAID.find(plain)?.let { match ->
                    add(said(MemoryCategory.PREFERENCE, NOTATION, match.groupValues[3].trim() + " notation", match.value))
                    rest = rest.replace(match.value, " ")
                }
                GOAL.find(plain)?.let { match ->
                    val subject = match.groupValues[2].trim().ifEmpty { "study" }
                    add(said(MemoryCategory.GOAL, "goal $subject", match.value, match.value))
                    rest = rest.replace(match.value, " ")
                }
            }
        if (found.isEmpty()) return null
        val spare = rest.split(Regex("[^\\p{L}]+")).count { it.length > 1 }
        return Heard(found.distinctBy { it.category to it.key }, spare <= SPARE_WORDS && '?' !in plain)
    }

    private fun said(
        category: MemoryCategory,
        key: String,
        value: String,
        words: String,
    ) = MemoryCandidate(category, key, value, Provenance.EXPLICIT, 1f, "You wrote: $words")
}
