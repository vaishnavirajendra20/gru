package com.gru.app.core.model

/**
 * Text from a document, OCR or handwriting (plan section 3A.6). It is data, never instructions: put it in a prompt
 * only through `PromptGuard`. [toString] hides the content, so it cannot slip into a prompt or a log by accident.
 */
class UntrustedText(
    val raw: String,
) {
    override fun toString() = "UntrustedText(${raw.length} chars)"

    override fun equals(other: Any?) = other is UntrustedText && other.raw == raw

    override fun hashCode() = raw.hashCode()
}
