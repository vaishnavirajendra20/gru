package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList

// Contract suites for the other providers. Each returns the rules broken; empty means it conforms.

private fun rules(vararg checks: Pair<Boolean, String>): List<String> = checks.filterNot { it.first }.map { it.second }

private fun ranked(confidences: List<Float>): List<String> =
    rules(
        confidences.all { it in 0f..1f } to "confidence is 0 to 1",
        (confidences == confidences.sortedDescending()) to "best candidate first",
    )

suspend fun embeddingContract(provider: EmbeddingProvider): List<String> {
    val texts = listOf("a cell", "a force", "a cell")
    val vectors = (provider.embed(texts, EmbedKind.PASSAGE) as? AppResult.Ok)?.value ?: return listOf("embed succeeds")
    val none = (provider.embed(emptyList(), EmbedKind.QUERY) as? AppResult.Ok)?.value
    return rules(
        (vectors.size == texts.size) to "one vector per text",
        vectors.all { it.size == provider.dimensions } to "vectors have the stated dimensions",
        (vectors.first().contentEquals(vectors.last())) to "same text, same vector",
        (none?.isEmpty() == true) to "no texts, no vectors",
    )
}

suspend fun rerankingContract(provider: RerankingProvider): List<String> {
    val passages = listOf("Cells are units of life.", "Force equals mass times acceleration.")
    val scores = (provider.score("what is a cell", passages) as? AppResult.Ok)?.value
    return rules((scores?.size == passages.size) to "one score per passage")
}

suspend fun ocrContract(
    provider: OcrProvider,
    image: ImageRef,
): List<String> {
    val blocks = (provider.recognize(image, setOf("en")) as? AppResult.Ok)?.value ?: return listOf("recognize succeeds")
    return rules(blocks.all { it.confidence in 0f..1f } to "confidence is 0 to 1")
}

suspend fun handwritingContract(
    provider: HandwritingRecognitionProvider,
    strokes: List<Stroke>,
): List<String> {
    val found = (provider.recognize(strokes, null, "en") as? AppResult.Ok)?.value ?: return listOf("recognize succeeds")
    return ranked(found.map { it.confidence })
}

suspend fun mathRecognitionContract(
    provider: MathRecognitionProvider,
    input: MathInput,
): List<String> {
    val found = (provider.recognize(input) as? AppResult.Ok)?.value ?: return listOf("recognize succeeds")
    return ranked(found.map { it.confidence })
}

suspend fun speechRecognitionContract(
    provider: SpeechRecognitionProvider,
    audio: Flow<AudioChunk>,
): List<String> {
    val events = provider.transcribe(audio).toList()
    val ends = events.count { it is TranscriptEvent.Final || it is TranscriptEvent.Failed }
    return rules(
        provider.offline to "works offline",
        (ends == 1 && events.lastOrNull() !is TranscriptEvent.Partial) to "one final or failed event, last",
    )
}

suspend fun speechSynthesisContract(provider: SpeechSynthesisProvider): List<String> {
    val events = provider.speak("Hello.", null, 1f).toList()
    val last = events.lastOrNull()
    return rules(
        (last is SpeechEvent.Failed || events.firstOrNull() == SpeechEvent.Started) to "starts with Started",
        (last == SpeechEvent.Finished || last is SpeechEvent.Failed) to "ends with Finished or Failed",
    )
}

suspend fun mathProviderContract(
    provider: MathProvider,
    request: ToolRequest,
): List<String> {
    val result = provider.run(request)
    return rules(
        (!result.ok || result.result != null) to "a success carries a result",
        (result.ok || !result.verified) to "a failure is never verified",
        (result.ok || result.error != null) to "a failure names its error",
    )
}
