package com.gru.app.core.assessment

private val CLAUSE_END = Regex("(?<=[.!?;])\\s+|\\n+")
private val WORD = Regex("[\\p{L}\\p{N}']+")
private val SUFFIX = Regex("(isation|ization|ising|izing|ises|izes|ised|ized|ise|ize|ing|ed|es|s|e)$")
private val NEGATIONS = setOf("not", "no", "never", "without", "cannot", "none", "nothing", "nor")
private val PLAIN_WORDS = setOf("a", "an", "the", "is", "are", "of", "to", "it", "and", "in", "that", "so", "be", "by", "its", "they")
private const val SHORTEST_STEM = 3

/** Words that turn a statement round: leave one out and most of the words still match, but not the meaning. */
private val REVERSING = setOf("resist", "resists", "oppose", "opposes", "opposed", "prevent", "prevents", "avoid", "avoids")

/** Pairs that say opposite things, each side in any of its forms. */
private val AGAINST =
    listOf(
        listOf("increase", "increases", "raise", "raises", "rise", "rises") to
            listOf("decrease", "decreases", "lower", "lowers", "reduce", "reduces", "fall", "falls"),
        listOf("loss", "lose", "loses", "lost", "gives") to listOf("gain", "gains", "gained", "accepts"),
        listOf("completely", "fully") to listOf("partly", "partially"),
        listOf("more") to listOf("less", "fewer"),
        listOf("donor") to listOf("acceptor"),
        listOf("same") to listOf("different"),
        listOf("larger", "bigger", "greater") to listOf("smaller"),
        listOf("speeds", "faster") to listOf("slows", "slower"),
        listOf("towards") to listOf("away"),
        listOf("directly") to listOf("inversely"),
        listOf("exothermic") to listOf("endothermic"),
        listOf("anode") to listOf("cathode"),
        listOf("oxidation", "oxidised", "oxidized") to listOf("reduction", "reduced"),
        listOf("positive") to listOf("negative"),
        listOf("parallel") to listOf("perpendicular"),
        listOf("maximum") to listOf("minimum"),
        listOf("converging", "convergent") to listOf("diverging", "divergent"),
    )

private fun stem(word: String) = SUFFIX.replace(word, "").takeIf { it.length >= SHORTEST_STEM } ?: word

private val FIGURE = Regex("(?<![\\p{L}\\d.])\\d+(?:\\.\\d+)?")

private val THOUSAND = Regex("(?<=\\d),(?=\\d{3}(?!\\d))")

/** Each number once, however it is written: 1,000 is 1000 and 9.80 is 9.8. */
private fun numbers(text: String) =
    FIGURE
        .findAll(text.replace(THOUSAND, ""))
        .map {
            it.value
                .toBigDecimal()
                .stripTrailingZeros()
                .toPlainString()
        }.toSet()

private val IN_WORDS =
    listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")
private val ORDINALS = listOf("first", "second", "third")

/** A student may write "two" or "first" where the book has 2 or 1. */
private fun inFigures(answer: String) =
    WORD.replace(answer.lowercase()) { word ->
        val count = IN_WORDS.indexOf(word.value)
        val place = ORDINALS.indexOf(word.value)
        when {
            count >= 0 -> "$count ${word.value}"
            place >= 0 -> "${place + 1} ${word.value}"
            else -> word.value
        }
    }

private fun words(text: String) = WORD.findAll(text.lowercase()).map { it.value }.toList()

private fun stems(text: String) = contentWords(text).map(::stem)

private fun negated(text: String) = words(text).count { it in NEGATIONS || it.endsWith("n't") } % 2 == 1

private fun opposed(
    point: Set<String>,
    said: Set<String>,
): Boolean =
    AGAINST.any { (one, other) ->
        fun only(
            set: Set<String>,
            side: List<String>,
            not: List<String>,
        ) = set.any { it in side } && set.none { it in not }
        (only(point, one, other) && only(said, other, one)) || (only(point, other, one) && only(said, one, other))
    }

/** How an answer stands to one statement: [sentence] is the part of the answer closest to it. */
data class Match(
    val share: Double,
    val sentence: String,
    /** The closest sentence says the opposite of the statement. */
    val opposite: Boolean,
    /** The statement turns on a word such as "resists" that the answer has nothing like. */
    val turnLost: Boolean = false,
)

/** The share of [statement]'s content that the answer says, and whether it says it the other way round. */
fun match(
    statement: String,
    answer: String,
): Match {
    val wanted = stems(statement).distinct()
    val sentences = answer.split(CLAUSE_END).filter(String::isNotBlank)
    if (wanted.isEmpty() || sentences.isEmpty()) return Match(0.0, "", false)
    val closest = sentences.maxBy { sentence -> stems(sentence).toSet().let { said -> wanted.count { it in said } } }
    val all = stems(answer).toSet()
    val share = wanted.count { it in all }.toDouble() / wanted.size
    // Numbers are too short to be content words, so they are held to separately.
    val asked = numbers(statement)
    val given = numbers(inFigures(answer))
    val otherNumbers = asked.isNotEmpty() && given.isNotEmpty() && !given.containsAll(asked)
    val opposite =
        otherNumbers || opposed(words(statement).toSet(), words(closest).toSet()) || negated(statement) != negated(closest)
    val numberLost = asked.isNotEmpty() && given.isEmpty()
    val turnLost = numberLost || (words(statement).any { it in REVERSING } && words(answer).none { it in REVERSING })
    return Match(share, closest.trim(), opposite, turnLost)
}

/** A string of terms with none of the small words of a sentence says nothing about how they are related. */
fun keywordsOnly(answer: String): Boolean {
    val all = words(answer)
    return all.size > SHORTEST_STEM && all.none { it in PLAIN_WORDS }
}
