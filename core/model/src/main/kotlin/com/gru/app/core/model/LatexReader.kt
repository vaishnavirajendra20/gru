package com.gru.app.core.model

/** One thing in an equation. */
internal sealed interface Node {
    /** A letter, digit, sign or the name of a symbol such as "pi". */
    data class Atom(
        val text: String,
        val command: Boolean = false,
    ) : Node

    data class Group(
        val nodes: List<Node>,
    ) : Node

    data class Fraction(
        val top: Node,
        val bottom: Node,
    ) : Node

    data class Root(
        val of: Node,
        val degree: Node?,
    ) : Node

    data class Script(
        val base: Node,
        val below: Node?,
        val above: Node?,
    ) : Node
}

private val TOKEN = Regex("""\\[A-Za-z]+|\\.|\S""")
private val SILENT =
    setOf("left", "right", "displaystyle", "textstyle", "limits", "nolimits", "quad", "qquad", "big", "Big", "bigl", "bigr")
private val WRAPPERS = setOf("mathrm", "mathbf", "mathit", "text", "textbf", "mathsf", "boldsymbol", "vec", "mathcal")

/** Reads the small part of LaTeX that equations use. It never fails: what it cannot follow is kept as written. */
internal class LatexReader(
    latex: String,
) {
    private val tokens = TOKEN.findAll(latex.take(MAX_LENGTH)).map { it.value }.toList()
    private var at = 0
    private var depth = 0

    fun all(): List<Node> {
        val out = mutableListOf<Node>()
        while (at < tokens.size) {
            out += sequence()
            // A closing brace with nothing open.
            if (at < tokens.size) at++
        }
        return out
    }

    private fun sequence(): List<Node> {
        val out = mutableListOf<Node>()
        while (at < tokens.size && tokens[at] != "}") {
            val token = tokens[at]
            if (token == "^" || token == "_") {
                at++
                script(out, token == "^", one())
            } else {
                out += one()
            }
        }
        return out
    }

    private fun script(
        out: MutableList<Node>,
        above: Boolean,
        what: Node,
    ) {
        val last = out.removeLastOrNull() ?: Node.Group(emptyList())
        val script = last as? Node.Script ?: Node.Script(last, null, null)
        out += if (above) script.copy(above = what) else script.copy(below = what)
    }

    private fun one(): Node {
        val token = tokens.getOrNull(at++) ?: return Node.Group(emptyList())
        return when {
            token == "{" -> group()
            !token.startsWith("\\") -> Node.Atom(token)
            token.length == 2 && !token[1].isLetter() -> Node.Atom(if (token[1] in "{}%$&#_") token.substring(1) else " ")
            else -> command(token.substring(1))
        }
    }

    private fun group(): Node {
        if (++depth > MAX_DEPTH) return Node.Group(emptyList())
        val inside = sequence()
        depth--
        if (tokens.getOrNull(at) == "}") at++
        return Node.Group(inside)
    }

    private fun command(name: String): Node =
        when {
            name == "frac" || name == "dfrac" || name == "tfrac" -> Node.Fraction(argument(), argument())

            name == "sqrt" -> root()

            // The formula reader writes "sin" as an operator name, letter by letter.
            name == "operatorname" -> Node.Atom(Symbols.write(listOf(argument())).replace(" ", ""), command = true)

            name in WRAPPERS -> argument()

            name in SILENT -> Node.Group(emptyList())

            else -> Node.Atom(name, command = true)
        }

    private fun argument(): Node = if (++depth > MAX_DEPTH) Node.Group(emptyList()) else one().also { depth-- }

    private fun root(): Node {
        var degree: Node? = null
        if (tokens.getOrNull(at) == "[") {
            val inside = mutableListOf<Node>()
            at++
            while (at < tokens.size && tokens[at] != "]") inside += one()
            at++
            degree = Node.Group(inside)
        }
        return Node.Root(argument(), degree)
    }

    private companion object {
        const val MAX_LENGTH = 2000
        const val MAX_DEPTH = 40
    }
}
