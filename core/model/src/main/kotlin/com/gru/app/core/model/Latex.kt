package com.gru.app.core.model

/** A stretch of an answer: words, or an equation set on a line of its own. */
sealed interface MathPart {
    data class Words(
        val text: String,
    ) : MathPart

    data class Equation(
        val latex: String,
    ) : MathPart
}

private val DISPLAY = Regex("""\$\$(.+?)\$\$|\\\[(.+?)\\]""", RegexOption.DOT_MATCHES_ALL)

// A lone "$" is usually money, so what it surrounds has to look like maths.
private val INLINE = Regex("""\\\((.+?)\\\)|\$(?=[^$\n]*[\\^_=])(?!\s)([^$\n]+?)(?<!\s)\$""")

/**
 * LaTeX read as text: symbols for the screen, the clipboard and exports, and words for a screen reader. It covers the
 * maths of this subject range; a command it does not know keeps its name, so nothing disappears.
 */
object Latex {
    /** [text] cut at its displayed equations, with the maths inside the words turned into symbols. */
    fun parts(text: String): List<MathPart> {
        val parts = mutableListOf<MathPart>()
        var from = 0
        for (match in DISPLAY.findAll(text)) {
            parts.words(text.substring(from, match.range.first))
            val latex =
                match.groupValues
                    .drop(1)
                    .first { it.isNotEmpty() }
                    .trim()
            if (latex.isNotEmpty()) parts += MathPart.Equation(latex)
            from = match.range.last + 1
        }
        parts.words(text.substring(from))
        return parts
    }

    /** [text] with every equation in it, displayed or not, written in symbols. */
    fun readable(text: String): String =
        parts(text).joinToString("\n") {
            when (it) {
                is MathPart.Words -> it.text
                is MathPart.Equation -> symbols(it.latex)
            }
        }

    /** One equation in symbols, such as "x = (−b ± √(b² − 4ac))/(2a)". */
    fun symbols(latex: String): String = Symbols.write(LatexReader(latex).all())

    /** One equation as it would be said aloud. */
    fun spoken(latex: String): String = Speech.write(LatexReader(latex).all())

    private fun MutableList<MathPart>.words(text: String) {
        val said = INLINE.replace(text.trim()) { symbols(it.groupValues[1].ifEmpty { it.groupValues[2] }) }
        if (said.isNotEmpty()) add(MathPart.Words(said))
    }
}
