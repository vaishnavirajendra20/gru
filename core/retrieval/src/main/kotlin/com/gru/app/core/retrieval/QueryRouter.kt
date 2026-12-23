package com.gru.app.core.retrieval

/** What kind of question was asked, and with it where the answer is looked for (plan T3.7.1). */
enum class Route {
    /** A quoted phrase or a formula: the words as written come first. */
    EXACT,

    /** An explanation: words and meaning together. Anything not recognised as another route. */
    CONCEPT,

    /** Where or what a term is defined: the word index on the term first. */
    DEFINITION,

    /** What is on a numbered page: that page, not a search (D-035). */
    PAGE,

    /** What the open document is about: the start of each of its sections (D-035). */
    OVERVIEW,

    /** Two things set side by side: passages for each. */
    COMPARISON,

    /** Several questions in one: passages for each. */
    MULTI_PART,

    /** How many files or pages there are: counted, not searched. */
    COUNT,

    /** The student's own mistakes, tests or revision: the files do not hold these. */
    HISTORY,
}

/** What to count for [Route.COUNT]. */
enum class Counting { FILES, PAGES }

/**
 * [queries] are what to search for: the term of a definition, the two sides of a comparison, the parts of a question
 * with several, otherwise the question itself.
 */
data class Routed(
    val route: Route,
    val queries: List<String>,
    val page: Int? = null,
    val counting: Counting? = null,
)

private fun rule(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

private val HISTORY =
    rule(
        """\b(did i (get|answer|do)\b.*\b(wrong|right)|(have )?i (got|answered) wrong|my (mistakes|errors|weak|score|marks|progress)""" +
            """|(what|which) (should|do) i (need to )?(revise|review|practi[sc]e)""" +
            """|how (many|often) .*\b(tests?|quizzes|quiz)\b.*\bi\b)""",
    )
private val COUNT =
    rule("""^\s*how many (documents|files|books|notes|pages)\b(?=.*\b(i|my|this|library|here|are there|in total)\b)""")
private val PAGE = rule("""\b(?:on|in|from|of|summari[sz]e|explain|read)\s+page\s+(\d{1,4})\b|^\s*page\s+(\d{1,4})\b""")

private const val THIS = """(this|the) (document|file|pdf|book|chapter|text|lesson|notes?)"""
private val OVERVIEW =
    rule(
        """^\s*(what('s| is| does)\s+$THIS\s+(all )?(about|cover|contain|discuss)""" +
            """|what (are|is) the (main|key) (topics?|points?|ideas?)( (of|in) $THIS)?\s*\??$""" +
            """|(give me |write )?(a |an )?(summary|overview|outline) of $THIS\s*[.?]?$""" +
            """|summari[sz]e ($THIS|this|it)\s*[.?]?$)""",
    )

private val DEFINITIONS =
    listOf(
        rule("""^\s*where (?:is|are) (.+?) (?:defined|introduced)\b"""),
        rule("""^\s*(?:which|what) page (?:defines|introduces) (.+?)\s*\??$"""),
        rule("""^\s*(?:what is |give |state )?(?:the )?definition of (.+?)\s*[.?]?$"""),
        rule("""^\s*define (.+?)\s*[.?]?$"""),
    )

private val COMPARISONS =
    listOf(
        rule("""\bdifferences? between (.+?) and (.+?)\s*[.?]?$"""),
        rule("""^\s*compare (.+?) (?:and|with|to) (.+?)\s*[.?]?$"""),
        rule("""^\s*how (?:is|are|do|does) (.+?) (?:differ from|different from) (.+?)\s*[.?]?$"""),
        rule("""^\s*(.+?) (?:vs\.?|versus) (.+?)\s*[.?]?$"""),
    )

// A second question starts after a question mark, or after "and" followed by another question word.
private val PARTS = rule("""\?\s+|\s+and\s+(?=(?:also\s+)?(?:what|how|why|when|where|which|who)\b)""")

// Symbols either side of = or ^, with any further terms: "v = u + at", "x^2".
private val FORMULA = Regex("""[\p{L}\p{N})\]]+(?:\s*[=^]\s*[\p{L}\p{N}(\[-]+)(?:\s*[=^+*/-]\s*[\p{L}\p{N}()\[\]]+)*""")

/** Sorts questions by fixed rules (plan T3.7.1). No model is asked: the rules are quick and can be read. */
object QueryRouter {
    fun route(question: String): Routed {
        val text = question.trim()
        return fixed(text) ?: structural(text) ?: searched(text)
    }

    private fun fixed(text: String): Routed? {
        val counted = COUNT.find(text)
        return when {
            HISTORY.containsMatchIn(text) -> {
                Routed(Route.HISTORY, emptyList())
            }

            counted != null -> {
                val pages = counted.groupValues[1].equals("pages", ignoreCase = true)
                Routed(Route.COUNT, emptyList(), counting = if (pages) Counting.PAGES else Counting.FILES)
            }

            else -> {
                null
            }
        }
    }

    private fun structural(text: String): Routed? {
        val page =
            PAGE.find(text)?.let { match ->
                match.groupValues
                    .drop(1)
                    .first { it.isNotEmpty() }
                    .toInt()
            }
        return when {
            '"' in text -> Routed(Route.EXACT, listOf(text))
            page != null -> Routed(Route.PAGE, listOf(text), page = page)
            OVERVIEW.containsMatchIn(text) -> Routed(Route.OVERVIEW, listOf(text))
            else -> null
        }
    }

    private fun searched(text: String): Routed {
        val term = DEFINITIONS.firstNotNullOfOrNull { it.find(text) }?.groupValues?.get(1)
        val sides = COMPARISONS.firstNotNullOfOrNull { it.find(text) }?.groupValues?.drop(1)
        val parts = text.split(PARTS).map { it.trim() }.filter { it.isNotEmpty() }
        val formula = FORMULA.find(text)?.value
        return when {
            term != null -> Routed(Route.DEFINITION, listOf(term))
            sides != null -> Routed(Route.COMPARISON, sides)
            parts.size > 1 -> Routed(Route.MULTI_PART, parts)
            formula != null -> Routed(Route.EXACT, listOf("\"$formula\""))
            else -> Routed(Route.CONCEPT, listOf(text))
        }
    }
}
