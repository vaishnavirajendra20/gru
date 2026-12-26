package com.gru.app.core.diagram

import com.gru.app.core.model.Relation

private const val SURE = 0.9f
private const val LIKELY = 0.7f
private const val GUESSY = 0.5f
private const val THIRD = 3
private const val FOURTH = 4

private fun rule(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

private val DEFINITION = rule("^(?:an? |the )?([a-z][a-z0-9' -]{2,50}?) (?:is|are) (?:an?|the) (.+)")
private val KINDS = rule("^(.+?) (?:is|are) (?:an? )?(?:typical |type of |kind of |form of |example of )(.+)")
private val EXAMPLES = rule("^(.+?) (?:is|are) the ([a-z -]+?)(?: and (.+?) are the ([a-z -]+?))?[.]")
private val CONSISTS = rule("(.+?) (?:consists of|contains|is made (?:up )?of|is composed of|comprises|is divided into) (.+)")
private val PART = rule("(.+?) (?:is|are) (?:a )?part of (.+)")
private val CAUSE =
    rule("(.+?) (?:causes?|leads? to|results? in|produces?|gives? rise to|releases?|brings? about)( [^.]+)")
private val BECAUSE = rule("(.+?) because (.+)")
private val REACTS = rule("(.+?) (?:reacts?|burns?)(?: .*?)? to (?:form|give|produce) (.+)")
private val CONVERTS = rule("(.+?) (?:is|are) (?:converted|changed|turned|transferred) (?:in)?to (.+)")
private val FASTER = rule("(.+?) (?:go|goes|happen|happens) faster when (?:the )?(.+?) is higher")
private val SPEEDS = rule("^(?:an? |the )?(.+?) (speeds up|slows down|increases|reduces) (?:an? |the )?(.+)")
private val LETS = rule("^(?:these |the )?(.+?) (?:let|lets|allow|allows) .+? (?:to )?((?:conduct|carry|move|react|flow)[a-z ]+)")
private val FORMS = rule("^(?:an? |the )?(.+?) forms when .+?(?:producing|giving|forming) (.+)")
private val AMOUNT =
    rule("^(.+?) (?:is|equals|=) (?:the )?(.+?) (multiplied by|divided by|times) (?:the )?(.+)")
private val PRODUCT = rule("^(.+?) (?:is|equals) (?:half )?(?:the )?(?:sum|product|ratio|rate) of (?:the )?(.+?) and (?:the )?(.+)")
private val PROPORTIONAL = rule("(.+?) (?:is )?(?:directly |inversely )?(?:proportional to|depends on|is determined by) (.+)")
private val REQUIRES = rule("(.+?) (?:requires|needs|relies on) (.+)")
private val BEFORE = rule("(.+?) (?:is followed by|comes before|happens before) (.+)")
private val AFTER = rule("(.+?) (?:comes after|happens after|follows) (.+)")
private val VERSUS = rule("(.+?), (?:while|whereas) (?:an? |the )?(.+)")
private val UNLIKE = rule("^unlike (.+?), (.+)")
private val IN_A = rule("^in an? ([a-z-]+ [a-z]+),")
private val ASSOCIATED = rule("(.+?) (?:is|are) (?:associated|linked|correlated) with (.+)")

private class CauseRule(
    val pattern: Regex,
    val read: (MatchResult) -> List<Link>,
)

/** The sentence patterns. Each reads one kind of wording and gives nothing when a term cannot be made out. */
internal object Patterns {
    /** The term a sentence says the meaning of. */
    fun defined(sentence: String): String? = DEFINITION.find(sentence)?.let { leadingTerm(it.groupValues[1]) }

    fun read(
        sentence: String,
        previous: String?,
    ): List<Link> =
        kinds(sentence) + parts(sentence) + causes(sentence) + amounts(sentence) + orders(sentence) +
            comparisons(sentence, previous)

    private fun link(
        from: String?,
        relation: Relation,
        to: String?,
        confidence: Float,
        label: String = "",
    ): List<Link> = if (from == null || to == null) emptyList() else listOf(Link(from, relation, to, confidence, label))

    private fun kinds(sentence: String): List<Link> {
        KINDS.find(sentence)?.let { match ->
            return link(trailingTerm(match.groupValues[1]), Relation.IS_A, leadingTerm(match.groupValues[2]), SURE)
        }
        val named = EXAMPLES.find(sentence)?.takeIf { it.groupValues[THIRD].isNotEmpty() }
        if (named != null) {
            val (first, firstKind, second, secondKind) = named.destructured
            return link(trailingTerm(first), Relation.IS_A, leadingTerm(firstKind), LIKELY) +
                link(leadingTerm(second), Relation.IS_A, leadingTerm(secondKind), LIKELY)
        }
        // "Speed is the distance divided by the time" says how it is worked out, not what kind of thing it is.
        val match = DEFINITION.find(sentence)?.takeIf { AMOUNT.find(sentence.substringBefore(',')) == null } ?: return emptyList()
        return link(leadingTerm(match.groupValues[1]), Relation.IS_A, leadingTerm(match.groupValues[2]), LIKELY)
    }

    private fun parts(sentence: String): List<Link> {
        PART.find(sentence)?.let {
            return link(trailingTerm(it.groupValues[1]), Relation.PART_OF, leadingTerm(it.groupValues[2]), SURE)
        }
        val match = CONSISTS.find(sentence) ?: return emptyList()
        val whole = leadingTerm(match.groupValues[1])
        val rest = match.groupValues[2]
        val inner = rest.substringAfter(" containing ", "")
        val outer = rest.substringBefore(" containing ").substringBefore(" with ")
        val first = listedTerms(outer).flatMap { link(it, Relation.PART_OF, whole, SURE) }
        val nested = listedTerms(inner.substringBefore(", with ")).flatMap { link(it, Relation.PART_OF, leadingTerm(outer), SURE) }
        val also = rest.substringAfter(", with ", "").let { link(leadingTerm(it), Relation.PART_OF, whole, LIKELY) }
        return first + nested + also
    }

    private fun causes(sentence: String): List<Link> {
        val found =
            simpleCauses(sentence) +
                (
                    FASTER
                        .find(sentence)
                        ?.let { match ->
                            link("higher " + match.groupValues[2], Relation.CAUSES, "faster " + match.groupValues[1].lowercase(), SURE)
                        }.orEmpty()
                )
        val linked = ASSOCIATED.find(sentence) ?: return found
        return found + link(trailingTerm(linked.groupValues[1]), Relation.RELATED, leadingTerm(linked.groupValues[2]), SURE)
    }

    private fun simpleCauses(sentence: String): List<Link> {
        REACTS.find(sentence)?.let { match ->
            val inputs = listedTerms(match.groupValues[1]).take(1)
            val outputs = listedTerms(match.groupValues[2])
            return inputs.flatMap { input -> outputs.flatMap { link(input, Relation.CAUSES, it, SURE, "forms") } }
        }
        // The first wording that fits is the one read.
        return CAUSE_RULES.firstNotNullOfOrNull { rule -> rule.pattern.find(sentence)?.let(rule.read) }.orEmpty()
    }

    private val CAUSE_RULES =
        listOf(
            CauseRule(CONVERTS) { causal(trailingTerm(it.part(1)), leadingTerm(it.part(2)), "becomes") },
            CauseRule(SPEEDS) { causal(leadingTerm(it.part(1)), leadingTerm(it.part(THIRD)), it.part(2)) },
            CauseRule(LETS) { causal(leadingTerm(it.part(1)), it.part(2).trim(), "lets") },
            CauseRule(FORMS) { causal(leadingTerm(it.part(1)), lastOf(it.part(2)), "produces") },
            CauseRule(CAUSE) { causal(leadingTerm(it.part(1)), leadingTerm(it.part(2)), "") },
            CauseRule(BECAUSE) { link(leadingTerm(it.part(2)), Relation.CAUSES, leadingTerm(it.part(1)), GUESSY) },
        )

    private fun causal(
        from: String?,
        to: String?,
        label: String,
    ) = link(from, Relation.CAUSES, to, LIKELY, label)

    private fun MatchResult.part(index: Int) = groupValues[index]

    /** "positive and negative ions" is about ions. */
    private fun lastOf(text: String): String? = words(text.substringBefore(" that ")).lastOrNull()

    private fun amounts(sentence: String): List<Link> {
        val subject: String?
        val factors: List<String?>
        val product = PRODUCT.find(sentence)
        val amount = AMOUNT.find(sentence)
        val other = PROPORTIONAL.find(sentence) ?: REQUIRES.find(sentence)
        when {
            product != null -> {
                subject = leadingSubject(product.groupValues[1])
                factors = listOf(leadingTerm(product.groupValues[2]), leadingTerm(product.groupValues[THIRD]))
            }

            amount != null -> {
                subject = leadingSubject(amount.groupValues[1])
                factors = listOf(leadingTerm(amount.groupValues[2]), leadingTerm(amount.groupValues[FOURTH]))
            }

            other != null -> {
                subject = leadingSubject(other.groupValues[1].substringAfterLast(" that "))
                factors = listOf(leadingTerm(other.groupValues[2]))
            }

            else -> {
                return emptyList()
            }
        }
        return factors.flatMap { link(subject, Relation.DEPENDS_ON, it, LIKELY) }
    }

    /** The thing being worked out: the start of the clause, without what only introduces it. */
    private fun leadingSubject(text: String): String? =
        leadingTerm(text.substringAfterLast(". ").replace(Regex("^(?:in .+?, |for example, )", RegexOption.IGNORE_CASE), ""))

    private fun orders(sentence: String): List<Link> {
        BEFORE.find(sentence)?.let {
            return link(trailingTerm(it.groupValues[1]), Relation.PRECEDES, leadingTerm(it.groupValues[2]), SURE)
        }
        val match = AFTER.find(sentence) ?: return emptyList()
        return link(leadingTerm(match.groupValues[2]), Relation.PRECEDES, trailingTerm(match.groupValues[1]), LIKELY)
    }

    private fun comparisons(
        sentence: String,
        previous: String?,
    ): List<Link> {
        UNLIKE.find(sentence)?.let {
            return link(leadingTerm(it.groupValues[1]), Relation.COMPARES, leadingTerm(it.groupValues[2]), SURE)
        }
        VERSUS.find(sentence)?.let {
            return link(leadingSubject(it.groupValues[1]), Relation.COMPARES, leadingTerm(it.groupValues[2]), LIKELY)
        }
        val here =
            IN_A
                .find(sentence)
                ?.groupValues
                ?.get(1)
                ?.lowercase()
        val before =
            previous
                ?.let { IN_A.find(it) }
                ?.groupValues
                ?.get(1)
                ?.lowercase()
        val same = here != null && before != null && here != before && here.substringAfter(' ') == before.substringAfter(' ')
        return if (same) link(before, Relation.COMPARES, here, LIKELY) else emptyList()
    }
}
