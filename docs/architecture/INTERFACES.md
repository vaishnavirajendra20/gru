# Provider interfaces and errors (Part 1.10, T1.10.3)

For `core/ai-api`, written as code in Part 2.7. Types crossing this boundary are ours; no runtime type (D-012).

```kotlin
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val error: AppError) : AppResult<Nothing>
}

enum class AppError {
    StorageFull, FileUnreadable, FileProtected, UnsupportedFormat, UnsupportedLanguage, ParseFailed, OcrFailed,
    ModelMissing, ModelCorrupt, ModelIncompatible, LicenceNotAccepted, PromptTooLong, OutOfMemory, ThermalLimit, Cancelled, Timeout,
    InvalidOutput, ToolRejected, DatabaseFailed, IndexCorrupt, BackupInvalid, Unknown,
}

interface LanguageModelProvider {
    fun capabilities(): LlmCapabilities // context length, constrained decoding, tools, accelerator, languages
    suspend fun load(asset: ModelAssetRef, config: LoadConfig): AppResult<Unit>
    suspend fun unload()
    fun createSession(): LlmSession
    suspend fun countTokens(text: String): Int
}

interface LlmSession : AutoCloseable {
    // Token | Metrics | Completed(reason) | Failed(error); cancel by cancelling the collector.
    fun generate(request: GenerationRequest): Flow<GenerationEvent>
}

interface EmbeddingProvider {
    val modelId: String; val modelVersion: String; val dimensions: Int; val maxTokens: Int
    suspend fun embed(texts: List<String>, kind: EmbedKind): AppResult<List<FloatArray>>
}

interface RerankingProvider { suspend fun score(query: String, passages: List<String>): AppResult<FloatArray> }
interface OcrProvider { suspend fun recognize(image: ImageRef, languages: Set<String>): AppResult<List<TextBlock>> }

interface HandwritingRecognitionProvider {
    suspend fun recognize(strokes: List<Stroke>, region: Rect?, language: String): AppResult<List<RecognitionCandidate>>
}

interface MathRecognitionProvider { suspend fun recognize(input: MathInput): AppResult<List<MathCandidate>> }

interface SpeechRecognitionProvider {
    fun transcribe(audio: Flow<AudioChunk>): Flow<TranscriptEvent> // partial, final with confidence, failed
}

interface SpeechSynthesisProvider {
    fun speak(text: String, voice: VoiceId?, rate: Float): Flow<SpeechEvent>
    fun pause(); fun resume(); fun stop()
}

interface MathProvider { suspend fun run(request: ToolRequest): ToolResult } // plan 8.6, allow-listed tools only
```

Changes from the plan sketch: no cloud provider (D-018); `MathProvider` added for the verification engine; errors are a closed list, mapped to user messages in the UI, logged by name only.
