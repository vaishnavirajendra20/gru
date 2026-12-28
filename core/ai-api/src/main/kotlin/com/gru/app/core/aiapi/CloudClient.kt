package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import kotlinx.coroutines.flow.Flow

/** Talks to a cloud company with the user's own key. Implemented in `ai/cloud`. */
interface CloudClient {
    /** Model ids the key can use, newest first. */
    suspend fun models(
        provider: CloudProvider,
        key: String,
    ): AppResult<List<String>>

    /** Ends with [GenerationEvent.Completed] or [GenerationEvent.Failed]; never throws for a network problem. */
    fun generate(
        config: CloudConfig,
        request: GenerationRequest,
    ): Flow<GenerationEvent>
}
