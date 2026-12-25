package com.gru.app.core.model

/**
 * LaTeX as the maths would be typed for calculation: "(x+1)/(2) = sqrt(9)". Null when it holds something that has no
 * typed form here, so that nothing is checked against a guess.
 */
object TypedMaths {
    private val SIGNS =
        mapOf("times" to "*", "cdot" to "*", "ast" to "*", "div" to "/", "pi" to "pi", "lbrack" to "(", "rbrack" to ")")
    private val FUNCTIONS = setOf("sin", "cos", "tan", "ln", "log", "exp")
    private val SPACES = setOf("\\,", "\\;", "\\!", "\\:", "\\ ")

    fun write(latex: String): String? = all(LatexReader(latex).all())?.trim()?.takeIf { it.isNotEmpty() }

    private fun all(nodes: List<Node>): String? {
        val out = StringBuilder()
        for (node in nodes) out.append(one(node) ?: return null)
        return out.toString()
    }

    private fun one(node: Node): String? =
        when (node) {
            is Node.Atom -> atom(node)
            is Node.Group -> all(node.nodes)
            is Node.Fraction -> fraction(node)
            is Node.Root -> root(node)
            is Node.Script -> script(node)
        }

    private fun atom(node: Node.Atom): String? {
        val name = node.text.removePrefix("\\")
        return when {
            node.text in SPACES -> " "
            !node.command && !node.text.startsWith("\\") -> node.text
            name in SIGNS -> SIGNS.getValue(name)
            name in FUNCTIONS -> name
            else -> null
        }
    }

    private fun fraction(node: Node.Fraction): String? {
        val top = one(node.top) ?: return null
        val bottom = one(node.bottom) ?: return null
        return "(($top)/($bottom))"
    }

    private fun root(node: Node.Root): String? {
        val of = one(node.of) ?: return null
        val degree = node.degree ?: return "sqrt($of)"
        return "(($of)^(1/(${one(degree) ?: return null})))"
    }

    private fun script(node: Node.Script): String? {
        // A letter with a number under it is another name, which calculation would read as a product.
        val base = one(node.base).takeIf { node.below == null } ?: return null
        val raised = node.above ?: return base
        val whole = if (node.base is Node.Atom) base else "($base)"
        return one(raised)?.let { "$whole^($it)" }
    }
}
