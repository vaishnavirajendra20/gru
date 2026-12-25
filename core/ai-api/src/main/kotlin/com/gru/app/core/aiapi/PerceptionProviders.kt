package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.UntrustedText

/*
 * Search and reading providers (plan section 8.1). Implementations arrive with their parts, in `ai/`. Everything
 * recognised from a page or from handwriting is untrusted data. Failures are values, not exceptions.
 */

enum class EmbedKind { QUERY, PASSAGE }

interface EmbeddingProvider {
    val modelId: String
    val modelVersion: String
    val dimensions: Int
    val maxTokens: Int

    /** How many tokens the model sees in [text], without its markers; works while the model is not installed. */
    fun countTokens(text: String): Int

    /** One vector of [dimensions] per text, in order. The same text and kind give the same vector. */
    suspend fun embed(
        texts: List<String>,
        kind: EmbedKind,
    ): AppResult<List<FloatArray>>

    /** Frees the model's memory; the next [embed] loads it again. */
    suspend fun release() {}
}

interface RerankingProvider {
    /** One score per passage, in order; higher is more relevant. */
    suspend fun score(
        query: String,
        passages: List<String>,
    ): AppResult<FloatArray>
}

/** An image in app storage. */
data class ImageRef(
    val path: String,
    val width: Int,
    val height: Int,
    /** Degrees, clockwise, the page was turned to straighten it before recognition. */
    val turned: Float = 0f,
)

/** Pixels of the image or page it came from. */
data class Box(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class TextBlock(
    val text: UntrustedText,
    val box: Box?,
    /** 0 to 1. */
    val confidence: Float,
)

interface OcrProvider {
    suspend fun recognize(
        image: ImageRef,
        languages: Set<String>,
    ): AppResult<List<TextBlock>>

    /** Frees the model's memory; the next [recognize] loads it again. */
    suspend fun release() {}
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val timeMs: Long,
    val pressure: Float,
)

data class Stroke(
    val points: List<StrokePoint>,
)

data class RecognitionCandidate(
    val text: UntrustedText,
    /** 0 to 1. */
    val confidence: Float,
    /** Character ranges the recogniser is unsure of. */
    val uncertain: List<IntRange> = emptyList(),
)

interface HandwritingRecognitionProvider {
    /** Best candidate first. [region] limits recognition to part of the page. */
    suspend fun recognize(
        strokes: List<Stroke>,
        region: Box?,
        language: String,
    ): AppResult<List<RecognitionCandidate>>
}

sealed interface MathInput {
    data class Strokes(
        val strokes: List<Stroke>,
    ) : MathInput

    /** A picture, or the [region] of one, holding a formula. */
    data class Image(
        val image: ImageRef,
        val region: Box? = null,
    ) : MathInput
}

interface MathRecognitionProvider {
    /** Structured expressions, best first. */
    suspend fun recognize(input: MathInput): AppResult<List<RecognitionCandidate>>

    /** Frees the model's memory; the next [recognize] loads it again. */
    suspend fun release() {}
}
