package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.UntrustedText
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Each suite is run against a minimal stand-in that conforms, and catches at least one that does not. */
class ContractTest {
    private val asset = ModelCatalogue.models.first().asset
    private val config = LoadConfig(contextLength = 512)
    private val image = ImageRef("page.png", 10, 10)

    private fun candidates(vararg confidence: Float) = AppResult.Ok(confidence.map { RecognitionCandidate(UntrustedText("x"), it) })

    @Test
    fun bothLanguageModelFakesConform() =
        runTest {
            val scripted = FakeLanguageModelProvider(reply = { listOf("one ", "two") })
            assertEquals(emptyList<String>(), languageModelContract(scripted, asset, File("unused"), config))
            val loose = UnconstrainedFakeProvider()
            assertEquals(emptyList<String>(), languageModelContract(loose, asset, File("unused"), config))
            val failing = FakeLanguageModelProvider(failLoad = AppError.ModelCorrupt)
            assertTrue("load succeeds" in languageModelContract(failing, asset, File("unused"), config))
        }

    @Test
    fun searchProviders() =
        runTest {
            val embedding =
                object : EmbeddingProvider {
                    override fun countTokens(text: String) = text.length

                    override val modelId = "e"
                    override val modelVersion = "1"
                    override val dimensions = 2
                    override val maxTokens = 8

                    override suspend fun embed(
                        texts: List<String>,
                        kind: EmbedKind,
                    ) = AppResult.Ok(texts.map { floatArrayOf(it.length.toFloat(), 1f) })
                }
            assertEquals(emptyList<String>(), embeddingContract(embedding))
            val reranker =
                object : RerankingProvider {
                    override suspend fun score(
                        query: String,
                        passages: List<String>,
                    ) = AppResult.Ok(FloatArray(passages.size))
                }
            assertEquals(emptyList<String>(), rerankingContract(reranker))
        }

    @Test
    fun recognitionProviders() =
        runTest {
            val ocr =
                object : OcrProvider {
                    override suspend fun recognize(
                        image: ImageRef,
                        languages: Set<String>,
                    ) = AppResult.Ok(listOf(TextBlock(UntrustedText("x"), null, 0.9f)))
                }
            assertEquals(emptyList<String>(), ocrContract(ocr, image))
            val handwriting =
                object : HandwritingRecognitionProvider {
                    override suspend fun recognize(
                        strokes: List<Stroke>,
                        region: Box?,
                        language: String,
                    ) = candidates(0.9f, 0.4f)
                }
            assertEquals(emptyList<String>(), handwritingContract(handwriting, emptyList()))
            val maths =
                object : MathRecognitionProvider {
                    override suspend fun recognize(input: MathInput) = candidates(0.2f, 0.8f)
                }
            assertEquals(listOf("best candidate first"), mathRecognitionContract(maths, MathInput.Image(image)))
        }

    @Test
    fun speechAndToolProviders() =
        runTest {
            val recogniser =
                object : SpeechRecognitionProvider {
                    override val offline = true

                    override fun transcribe(audio: kotlinx.coroutines.flow.Flow<AudioChunk>) =
                        flowOf(TranscriptEvent.Final(UntrustedText("x"), 1f))
                }
            assertEquals(emptyList<String>(), speechRecognitionContract(recogniser, emptyFlow()))
            val voice =
                object : SpeechSynthesisProvider {
                    override suspend fun voices() = emptyList<VoiceId>()

                    override fun speak(
                        text: String,
                        voice: VoiceId?,
                        rate: Float,
                    ) = flowOf(SpeechEvent.Started, SpeechEvent.Finished)

                    override fun pause() = Unit

                    override fun resume() = Unit

                    override fun stop() = Unit
                }
            assertEquals(emptyList<String>(), speechSynthesisContract(voice))
            val tool =
                object : MathProvider {
                    override suspend fun run(request: ToolRequest) = ToolResult(ok = false, verified = true)
                }
            val request = ToolRequest(MathTool.EVALUATE, "{}", 1000)
            assertEquals(2, mathProviderContract(tool, request).size)
        }
}
