package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult

/**
 * Embeds only while the language model is neither loading nor replying (plan T3.5.1): the two have not been measured
 * safe to run at once on any device. Asking with no texts, which only checks the model is there, does not wait.
 */
class ScheduledEmbeddingProvider(
    private val embeddings: EmbeddingProvider,
    private val language: ModelLifecycle,
) : EmbeddingProvider by embeddings {
    override suspend fun embed(
        texts: List<String>,
        kind: EmbedKind,
    ): AppResult<List<FloatArray>> =
        if (texts.isEmpty()) {
            embeddings.embed(texts, kind)
        } else {
            language.alone { embeddings.embed(texts, kind) }
        }
}
