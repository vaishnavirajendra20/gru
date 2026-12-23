package com.gru.app.core.model

/**
 * What made a set of stored vectors (plan T3.5.2). [key] is what each vector is stored under; a different model or
 * version has a different key, so its vectors are made again.
 */
data class EmbeddingSet(
    val key: String,
    val modelId: String,
    val modelVersion: String,
    val dimensions: Int,
    val normalization: String,
    val createdAt: Long,
)
