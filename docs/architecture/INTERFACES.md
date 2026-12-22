# Provider interfaces and errors (Part 1.10, T1.10.3)

The code in `core/ai-api` is the reference (written in Part 2.7). Types crossing this boundary are ours; no runtime type (D-012). Failures are `AppResult` values with the closed `AppError` list in `core/model`.

| Interface | File | Contract suite | Implementation |
|---|---|---|---|
| `LanguageModelProvider`, `ModelSession` | `LanguageModelProvider.kt` | `languageModelContract` | `ai/litert`; `ModelLifecycle` wraps it; two fakes |
| `EmbeddingProvider` | `PerceptionProviders.kt` | `embeddingContract` | Part 3.x |
| `RerankingProvider` | `PerceptionProviders.kt` | `rerankingContract` | Part 3.x |
| `OcrProvider` | `PerceptionProviders.kt` | `ocrContract` | later |
| `HandwritingRecognitionProvider`, `MathRecognitionProvider` | `PerceptionProviders.kt` | `handwritingContract`, `mathRecognitionContract` | later |
| `SpeechRecognitionProvider`, `SpeechSynthesisProvider` | `SpeechAndToolProviders.kt` | `speechRecognitionContract`, `speechSynthesisContract` | later |
| `MathProvider` | `SpeechAndToolProviders.kt` | `mathProviderContract` | later |

An implementation is done only when its contract suite returns no broken rules.

Changes from the plan sketch: no cloud provider (D-018); `MathProvider` added for the verification engine; errors are a closed list, mapped to user messages in the UI, logged by name only.
