package com.gru.app.core.model

private val WORDS =
    mapOf(
        "=" to "equals",
        "+" to "plus",
        "-" to "minus",
        "<" to "is less than",
        ">" to "is greater than",
        "(" to "open bracket",
        ")" to "close bracket",
        "times" to "times",
        "cdot" to "times",
        "div" to "divided by",
        "pm" to "plus or minus",
        "mp" to "minus or plus",
        "leq" to "is at most",
        "le" to "is at most",
        "geq" to "is at least",
        "ge" to "is at least",
        "neq" to "is not equal to",
        "approx" to "is about",
        "propto" to "is proportional to",
        "infty" to "infinity",
        "to" to "goes to",
        "rightarrow" to "goes to",
        "longrightarrow" to "goes to",
        "rightleftharpoons" to "is in equilibrium with",
        "int" to "the integral",
        "sum" to "the sum",
        "partial" to "partial",
        "degree" to "degrees",
        "circ" to "degrees",
        "sin" to "sine",
        "cos" to "cosine",
        "tan" to "tan",
        "ln" to "natural log",
        "log" to "log",
        "lim" to "the limit",
        "/" to "over",
    )

/** Writes an equation as it would be said. */
internal object Speech {
    fun write(nodes: List<Node>): String = nodes.map(::one).filter { it.isNotBlank() }.joinToString(" ")

    private fun one(node: Node): String =
        when (node) {
            is Node.Atom -> WORDS[node.text] ?: node.text.trim()
            is Node.Group -> write(node.nodes)
            is Node.Fraction -> "the fraction ${one(node.top)} over ${one(node.bottom)}, end fraction"
            is Node.Root -> root(node)
            is Node.Script -> one(node.base) + below(node) + above(node)
        }

    private fun root(node: Node.Root): String {
        val name =
            when (val degree = node.degree?.let(::one)) {
                null -> "the square root"
                "3" -> "the cube root"
                else -> "root $degree"
            }
        return "$name of ${one(node.of)}, end root"
    }

    private fun below(node: Node.Script) = node.below?.let { " sub ${one(it)}" }.orEmpty()

    private fun above(node: Node.Script): String =
        when (val power = node.above?.let(::one)) {
            null -> ""
            "2" -> " squared"
            "3" -> " cubed"
            "degrees" -> " degrees"
            else -> " to the power $power"
        }
}
