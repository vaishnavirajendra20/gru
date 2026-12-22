package com.gru.app.core.common

import com.gru.app.core.model.AppError

/** Expected failures are values, not exceptions. */
sealed interface AppResult<out T> {
    data class Ok<T>(
        val value: T,
    ) : AppResult<T>

    data class Err(
        val error: AppError,
    ) : AppResult<Nothing>
}
