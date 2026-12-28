package com.gru.app.core.model

/** A company whose key the student (or a parent) may add. Gemini is left out: its terms bar users under 18. */
enum class CloudProvider(
    val label: String,
) {
    ANTHROPIC("Claude"),
    OPENAI("OpenAI"),
}

data class CloudConfig(
    val provider: CloudProvider,
    val model: String,
    val key: String,
    val enabled: Boolean = true,
) {
    /** The key never reaches a log or a crash report through this. */
    override fun toString() = "CloudConfig($provider, $model, enabled=$enabled)"
}
