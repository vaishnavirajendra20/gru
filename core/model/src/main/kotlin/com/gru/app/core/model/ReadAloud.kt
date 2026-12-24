package com.gru.app.core.model

/**
 * Where reading aloud will plug in (plan T4.9.2, F-052). The engine comes in Stage 9; nothing implements this yet.
 * [onWord] is told which characters of the text are being said, so that they can be shown.
 */
interface ReadAloud {
    fun speak(
        text: String,
        onWord: (IntRange) -> Unit,
    )

    fun stop()
}
