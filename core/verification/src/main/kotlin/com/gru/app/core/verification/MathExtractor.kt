package com.gru.app.core.verification

// Words that are spelled like products of letters and must not be read as maths.
private val WORDS =
    setOf(
        "an",
        "and",
        "are",
        "as",
        "be",
        "can",
        "do",
        "for",
        "he",
        "how",
        "if",
        "in",
        "is",
        "it",
        "its",
        "me",
        "my",
        "of",
        "on",
        "or",
        "so",
        "the",
        "to",
        "us",
        "we",
        "why",
        "you",
    )
private const val LONGEST_PRODUCT = 3

private val LEAD = Regex("""^\s*(?:(?:can|could) you |please |now )*""", RegexOption.IGNORE_CASE)
private val TAIL = Regex("""\s*(?:,? *please)?\s*[?.!]*\s*$""", RegexOption.IGNORE_CASE)
private const val OF = "(?:the )?"

private fun rule(pattern: String) = Regex("^(?:$pattern)$", RegexOption.IGNORE_CASE)

private val SOLVE = rule("""solve(?: for (?<first>[a-z]))?:? (?<eq>.+?)(?:,? (?:solve )?for (?<unknown>[a-z]\d?))?""")
private val REARRANGE =
    rule("""(?:rearrange|make (?<subject>[a-z]\d?) the subject of):? (?<eq>.+?)(?: (?:for|to find) (?<unknown>[a-z]\d?))?""")
private val DIFFERENTIATE =
    rule("""(?:differentiate|${OF}derivative of|find ${OF}derivative of|d/d[a-z]) (?<e>.+?)(?: with respect to (?<v>[a-z]))?""")
private val INTEGRATE =
    rule(
        """(?:(?:find |work out |evaluate )?${OF}integral of|integrate) (?<e>.+?)(?: d(?<v>[a-z]))?""" +
            """(?: (?:from|between) (?<from>\S+) (?:to|and) (?<to>\S+))?""",
    )
private val LIMIT =
    rule("""(?:find |what is )?${OF}limit of (?<e>.+?) as (?<v>[a-z]) (?:->|→|tends to|approaches|goes to) (?<at>\S+)""")
private val SIMPLIFY = rule("""(?:simplify|expand):? (?<e>.+)""")
private val EVALUATE = rule("""(?:what is|what's|work out|calculate|evaluate|compute|find):? (?<e>.+)""")

private val BALANCE = rule("""balance(?: (?:the |this )?(?:chemical )?(?:equation|reaction))?:? (?<r>.+)""")
private val MOLAR_MASS =
    rule("""(?:(?:what is|what's|find|calculate|work out) )?(?:the )?(?:molar mass|molecular mass|relative formula mass|mr) of (?<f>\S+)""")
private val CONVERT = rule("""convert (?<q>.+?) (?:to|into|in) (?<unit>\S+)""")

/** Chemistry and unit questions, taken only when what they name can be read. */
private fun science(asked: String): ToolRequest? {
    val reaction =
        BALANCE
            .matchEntire(asked)
            ?.groups
            ?.get("r")
            ?.value
    val formula =
        MOLAR_MASS
            .matchEntire(asked)
            ?.groups
            ?.get("f")
            ?.value
    val convert = CONVERT.matchEntire(asked)
    return when {
        reaction != null -> {
            ToolRequest(ToolName.BALANCE, mapOf("reaction" to reaction)).takeIf { reaction(reaction) != null }
        }

        formula != null -> {
            ToolRequest(ToolName.MOLAR_MASS, mapOf("formula" to formula)).takeIf { molarMass(formula) != null }
        }

        convert != null -> {
            val quantity = convert.groups["q"]!!.value
            val unit = convert.groups["unit"]!!.value
            val fits = Quantity.parse(quantity)?.takeIf { it.unit.isNotEmpty() }?.to(unit) != null
            ToolRequest(ToolName.CONVERT, mapOf("quantity" to quantity, "to" to unit)).takeIf { fits }
        }

        else -> {
            null
        }
    }
}

/** Whether [text] is nothing but maths this engine reads. */
fun isMaths(text: String): Boolean {
    val words = Regex("""[A-Za-z]+""").findAll(text).map { it.value.lowercase() }
    val names = Func.entries.map { it.name.lowercase() } + "pi"
    if (words.any { word -> word !in names && (word in WORDS || word.length > LONGEST_PRODUCT) }) return false
    return try {
        text.split('=', ';').forEach { Parser.parse(it) }
        true
    } catch (_: MathError) {
        false
    }
}

private fun request(
    tool: ToolName,
    vararg args: Pair<String, String?>,
): ToolRequest? {
    val given = args.mapNotNull { (key, value) -> value?.takeIf(String::isNotBlank)?.let { key to it.trim() } }.toMap()
    val written = listOf("expression", "equation").mapNotNull(given::get)
    return ToolRequest(tool, given).takeIf { written.all(::isMaths) }
}

/**
 * The calculation a question asks for in so many words, such as "solve 2x + 3 = 11" (plan T6.3.3). No model is used;
 * anything it is not sure of is null. Only the student's own words are ever read, never a document's.
 */
object MathExtractor {
    fun find(question: String): ToolRequest? {
        val asked = question.replace(LEAD, "").replace(TAIL, "").replace('’', '\'')
        // A reaction is written with "=" or an arrow, so chemistry is looked for before equations.
        return science(asked) ?: solve(asked) ?: calculus(asked) ?: other(asked)
    }

    private fun MatchResult.named(name: String) = groups[name]?.value

    private fun solve(asked: String): ToolRequest? {
        SOLVE.matchEntire(asked)?.let {
            val equations = it.named("eq")!!.split(Regex("""\s+and\s+|;|,""")).joinToString(";")
            return request(ToolName.SOLVE, "equation" to equations, "unknown" to (it.named("unknown") ?: it.named("first")))
                ?.takeIf { _ -> '=' in equations }
        }
        REARRANGE.matchEntire(asked)?.let {
            return request(ToolName.SOLVE, "equation" to it.named("eq"), "unknown" to (it.named("unknown") ?: it.named("subject")))
        }
        // A bare equation is a request to solve it.
        return if (asked.count { it == '=' } == 1) request(ToolName.SOLVE, "equation" to asked) else null
    }

    private fun calculus(asked: String): ToolRequest? {
        DIFFERENTIATE.matchEntire(asked)?.let {
            return request(ToolName.DIFFERENTIATE, "expression" to stripped(it.named("e")!!), "variable" to it.named("v"))
        }
        INTEGRATE.matchEntire(asked)?.let {
            return request(
                ToolName.INTEGRATE,
                "expression" to stripped(it.named("e")!!),
                "variable" to it.named("v"),
                "from" to it.named("from"),
                "to" to it.named("to"),
            )
        }
        return LIMIT.matchEntire(asked)?.let {
            request(ToolName.LIMIT, "expression" to it.named("e"), "variable" to it.named("v"), "at" to it.named("at"))
        }
    }

    /** "f(x) = x^2" and "y = x^2" name the function before writing it. */
    private fun stripped(written: String) = written.replace(Regex("""^\s*(?:[a-z]\([a-z]\)|y)\s*=\s*""", RegexOption.IGNORE_CASE), "")

    private fun other(asked: String): ToolRequest? {
        SIMPLIFY.matchEntire(asked)?.let { return request(ToolName.SIMPLIFY, "expression" to it.named("e")) }
        val sum = EVALUATE.matchEntire(asked)?.named("e") ?: asked
        // Only a sum of numbers: a letter or a single number asks for something else.
        val calculation = sum.any(Char::isDigit) && sum.any { it in "+-*/^×÷√()²³−" }
        return if (calculation) request(ToolName.EVALUATE, "expression" to sum) else null
    }
}
