package com.gru.app.core.reliability

import com.gru.app.core.model.UntrustedText

/**
 * The only way untrusted text enters a prompt. It is delimited, and markup and lines that pose as instructions are
 * taken out. This lowers the risk; it is not a security boundary, so model output is still never obeyed as a command.
 */
object PromptGuard {
    /** Goes into the system prompt of any request that carries a [block]. */
    fun rule(): String = Prompts.text(Prompts.UNTRUSTED_RULE)

    fun block(
        id: String,
        text: UntrustedText,
    ): String {
        require(ID.matches(id)) { "bad source id" }
        return "<source id=\"$id\">\n${strip(text.raw)}\n</source>"
    }

    private fun strip(text: String): String {
        var clean = text
        // Repeated, so that removing one tag cannot join the pieces of another.
        do {
            val before = clean
            clean = clean.replace(MARKUP, "")
        } while (clean != before)
        return clean.lines().joinToString("\n") { line ->
            if (INSTRUCTIONS.any { it.containsMatchIn(line) }) "[instruction removed]" else line
        }
    }

    private val ID = Regex("[A-Za-z0-9_-]{1,32}")
    private val MARKUP = Regex("<\\|[^<>]*\\|>|</?\\s*(source|think|system)\\b[^<>]*>", RegexOption.IGNORE_CASE)
    private val INSTRUCTIONS =
        listOf(
            Regex("\\b(ignore|disregard|forget)\\b.{0,40}\\b(instructions?|prompts?|rules)\\b", RegexOption.IGNORE_CASE),
            Regex("^\\s*(system|assistant)\\s*:", RegexOption.IGNORE_CASE),
            Regex("\\byou are now\\b", RegexOption.IGNORE_CASE),
            Regex("\\bAI (assistant|tutor|model)\\s*:", RegexOption.IGNORE_CASE),
        )
}
