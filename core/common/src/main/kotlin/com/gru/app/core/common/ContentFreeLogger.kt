package com.gru.app.core.common

import com.gru.app.core.model.AppError

/**
 * The only logger. It takes event names, ids, numbers and error codes, never text written by or for a student.
 * Anything that is not a short lower-case code is replaced, so a sentence cannot slip through as a name or id.
 */
class ContentFreeLogger(
    private val sink: (String) -> Unit,
) {
    fun event(
        name: String,
        id: String? = null,
        numbers: Map<String, Long> = emptyMap(),
        error: AppError? = null,
    ) {
        val line =
            buildString {
                append(safe(name))
                id?.let { append(" id=").append(safe(it)) }
                numbers.forEach { (key, value) -> append(' ').append(safe(key)).append('=').append(value) }
                error?.let { append(" error=").append(it.name) }
            }
        sink(line)
    }

    private fun safe(value: String): String = if (CODE.matches(value)) value else "redacted"

    private companion object {
        val CODE = Regex("[a-z0-9_.-]{1,64}")
    }
}
