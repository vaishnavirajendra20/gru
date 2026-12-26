package com.gru.app.core.voice

import com.gru.app.core.model.Latex

/** Turns what is shown into what should be said (plan T9.9.2). */
object SpeechText {
    private val equation = Regex("""\$\$(.+?)\$\$|\\\[(.+?)\\]|\\\((.+?)\\\)|\$([^$\n]+)\$""", RegexOption.DOT_MATCHES_ALL)

    /** Citation marks such as [S1] or [2, 3] mean nothing when heard. */
    private val citation = Regex("""\s*\[(?:[A-Za-z]?\d+(?:\s*,\s*[A-Za-z]?\d+)*)]""")
    private val page = Regex("""\b(pp?)\.\s*(?=\d)""")
    private val markup = Regex("""(\*\*|__|`)|^\s{0,3}(#{1,6}\s+|[-*•]\s+)""", RegexOption.MULTILINE)
    private val metresSquared = Regex("""\b(m|cm|km)/s(²|\^2)""")

    private val symbols =
        listOf(
            "²" to " squared",
            "³" to " cubed",
            "×" to " times ",
            "÷" to " divided by ",
            "±" to " plus or minus ",
            "−" to " minus ",
            "√" to " the square root of ",
            "≤" to " is at most ",
            "≥" to " is at least ",
            "≠" to " is not equal to ",
            "≈" to " is about ",
            "∝" to " is proportional to ",
            "→" to " goes to ",
            "⇌" to " is in equilibrium with ",
            "=" to " equals ",
            "°C" to " degrees Celsius",
            "°" to " degrees",
            "Δ" to " delta ",
            "π" to " pi ",
            "θ" to " theta ",
            "λ" to " lambda ",
            "μ" to " mu ",
            "ω" to " omega ",
        )

    fun prepare(shown: String): String {
        var text = equation.replace(shown) { match -> " " + Latex.spoken(match.groupValues.drop(1).first(String::isNotEmpty)) + " " }
        text = citation.replace(text, "")
        text = page.replace(text) { if (it.groupValues[1] == "pp") "pages " else "page " }
        text = markup.replace(text, "")
        text = metresSquared.replace(text) { "${unit(it.groupValues[1])} per second squared" }
        symbols.forEach { (symbol, said) -> text = text.replace(symbol, said) }
        return text.replace(Regex("[ \\t]+"), " ").replace(Regex(" ([.,;:?!])"), "$1").trim()
    }

    private fun unit(short: String) =
        when (short) {
            "cm" -> "centimetres"
            "km" -> "kilometres"
            else -> "metres"
        }
}
