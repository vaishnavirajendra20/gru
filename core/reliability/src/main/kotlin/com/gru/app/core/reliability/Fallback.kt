package com.gru.app.core.reliability

/** Fixed replies for when the model cannot be trusted (plan section 3A.4). */
enum class Fallback(
    private val ref: PromptRef,
) {
    HINT(Prompts.FALLBACK_HINT),
    COULD_NOT_VERIFY(Prompts.FALLBACK_UNVERIFIED),
    ;

    fun text(): String = Prompts.text(ref)
}
