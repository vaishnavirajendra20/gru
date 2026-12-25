package com.gru.app.core.model

private val SYMBOLS =
    mapOf(
        "alpha" to "α",
        "beta" to "β",
        "gamma" to "γ",
        "delta" to "δ",
        "epsilon" to "ε",
        "varepsilon" to "ε",
        "theta" to "θ",
        "lambda" to "λ",
        "mu" to "μ",
        "nu" to "ν",
        "pi" to "π",
        "rho" to "ρ",
        "sigma" to "σ",
        "tau" to "τ",
        "phi" to "φ",
        "varphi" to "φ",
        "psi" to "ψ",
        "omega" to "ω",
        "eta" to "η",
        "kappa" to "κ",
        "Delta" to "Δ",
        "Sigma" to "Σ",
        "Omega" to "Ω",
        "Phi" to "Φ",
        "Lambda" to "Λ",
        "Pi" to "Π",
        "times" to "×",
        "cdot" to "·",
        "div" to "÷",
        "pm" to "±",
        "mp" to "∓",
        "leq" to "≤",
        "le" to "≤",
        "geq" to "≥",
        "ge" to "≥",
        "neq" to "≠",
        "approx" to "≈",
        "equiv" to "≡",
        "propto" to "∝",
        "infty" to "∞",
        "to" to "→",
        "rightarrow" to "→",
        "longrightarrow" to "→",
        "rightleftharpoons" to "⇌",
        "leftrightarrow" to "↔",
        "int" to "∫",
        "sum" to "Σ",
        "prod" to "Π",
        "partial" to "∂",
        "nabla" to "∇",
        "degree" to "°",
        "circ" to "°",
        "cdots" to "…",
        "ldots" to "…",
        "dots" to "…",
        "Rightarrow" to "⇒",
        "therefore" to "∴",
        "angle" to "∠",
        "perp" to "⊥",
        "parallel" to "∥",
        "in" to "∈",
        "prime" to "′",
    )

private val SPACED =
    setOf("=", "+", "−", "±", "∓", "≤", "≥", "≠", "≈", "≡", "∝", "→", "⇌", "↔", "⇒", "×", "÷", "<", ">")

private val RAISED = "0123456789+−=()n".zip("⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿ").toMap()
private val LOWERED = "0123456789+−=()".zip("₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎").toMap()

// What can stand above or below a fraction's line without brackets.
private val TOP = Regex("""[^\s+−±∓=<>/]+""")
private val BOTTOM = Regex("""\p{Nd}+(\.\p{Nd}+)?|\p{L}[⁰¹²³⁴-⁹ⁿ₀-₉]*""")

/** Writes an equation on one line in symbols. */
internal object Symbols {
    fun write(nodes: List<Node>): String {
        val out = StringBuilder()
        var named = false
        for ((index, node) in nodes.withIndex()) {
            var text = one(node)
            if (text.isBlank()) continue
            // "1/2at" would read as one over two a t.
            if (node is Node.Fraction && isFactor(nodes.getOrNull(index + 1))) text = "($text)"
            // A named function is set apart from what it acts on; a sign from what is on both its sides.
            val function = isFunction(node)
            val apart = out.isNotEmpty() && out.last().isLetterOrDigit()
            val afterName = named && text.first().isLetterOrDigit()
            if (afterName || (function && apart)) out.append(' ')
            out.append(if (isBetween(text, out)) " $text " else text)
            named = function || (node is Node.Script && isFunction(node.base))
        }
        return out.toString().replace(Regex(" {2,}"), " ").trim()
    }

    private fun isFactor(next: Node?): Boolean {
        val first = next?.let(::one)?.firstOrNull() ?: return false
        return first.isLetterOrDigit() || first == '(' || first == '√'
    }

    private fun isFunction(node: Node) = node is Node.Atom && node.command && node.text !in SYMBOLS

    private fun isBetween(
        sign: String,
        before: CharSequence,
    ) = sign in SPACED && before.isNotBlank() && before.trimEnd().last() !in "=(+−×÷±"

    private fun one(node: Node): String =
        when (node) {
            is Node.Atom -> atom(node)
            is Node.Group -> write(node.nodes)
            is Node.Fraction -> "${bracketed(node.top, TOP)}/${bracketed(node.bottom, BOTTOM)}"
            is Node.Root -> root(node)
            is Node.Script -> one(node.base) + script(node.below, LOWERED, "_") + script(node.above, RAISED, "^")
        }

    private fun atom(node: Node.Atom) =
        when {
            node.command -> SYMBOLS[node.text] ?: node.text
            node.text == "-" -> "−"
            node.text == "~" -> " "
            else -> node.text
        }

    private fun bracketed(
        node: Node,
        bare: Regex,
    ): String {
        val text = one(node)
        return if (bare.matches(text)) text else "($text)"
    }

    private fun root(node: Node.Root): String {
        val sign =
            when (node.degree?.let(::one)) {
                null -> "√"
                "3" -> "∛"
                else -> script(node.degree, RAISED, "^") + "√"
            }
        val of = one(node.of)
        return sign + if (of.length == 1 || of.all(Char::isDigit)) of else "($of)"
    }

    /** Raised or lowered characters where the letters exist for all of it, else marked with [mark]. */
    private fun script(
        node: Node?,
        forms: Map<Char, Char>,
        mark: String,
    ): String {
        val text = node?.let(::one)?.replace(" ", "") ?: return ""
        return when {
            text == "°" || text == "′" -> text
            text.all { it in forms } -> text.map(forms::getValue).joinToString("")
            text.length == 1 -> "$mark$text"
            else -> "$mark($text)"
        }
    }
}
