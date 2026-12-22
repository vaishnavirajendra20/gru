package com.gru.app.ai.litert

import com.gru.app.core.model.AppError

/**
 * Turns what the runtime throws into our closed error list. The runtime gives only a message, so the text is matched
 * for memory trouble; anything else is named after the stage it happened in.
 */
internal fun errorFor(
    failure: Throwable,
    whileLoading: Boolean,
): AppError =
    when {
        failure is OutOfMemoryError || failure.saysOutOfMemory() -> AppError.OutOfMemory
        failure is UnsatisfiedLinkError -> AppError.ModelIncompatible
        whileLoading -> AppError.ModelCorrupt
        else -> AppError.Unknown
    }

private fun Throwable.saysOutOfMemory(): Boolean {
    val text = message.orEmpty().lowercase()
    return "out of memory" in text || "failed to allocate" in text
}
