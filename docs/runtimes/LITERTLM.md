# LiteRT-LM (T1.5.1)

Read 2026-12-22 from the official Android and overview pages (developers.google.com/edge/litert-lm) and from the `litertlm-android` 0.21.0 AAR on disk. Statements marked VENDOR are the vendor's, not our measurements.

## PoC
`docs/spikes/code/spike-a/` (throwaway app, Part 0.5): loads a `.litertlm` file from app storage, runs the fixed 10-prompt set (5 grounded, 3 explanation, 2 structured JSON) N times, records load time, time to first chunk, chunks per second, peak RAM (VmHWM) per run into JSON. Rebuilt in this part: see section "Build" below. It ran on the emulator only (results in `COMPARISON.md`); device runs are Q-001/Q-002 (D-010).

## Model format and models
- Format: `.litertlm`, published at huggingface.co/litert-community. Not GGUF.
- VENDOR overview table (subset): Gemma4-E2B 2583 MB, Gemma4-E4B 3654 MB, Gemma-3n-E2B 2965 MB, Gemma-3n-E4B 4235 MB, Gemma3-1B 1005 MB, FunctionGemma 289 MB, phi-4-mini 3906 MB, Qwen2.5-1.5B 1598 MB, Qwen3-0.6B 586 MB, Qwen2.5-0.5B 521 MB; embedding models EmbeddingGemma 2 (165 to 485 MB).
- Licences are per model; checked in Part 1.6, not here.

## API surface (package `com.google.ai.edge.litertlm`)
- `Engine(EngineConfig(modelPath, backend, visionBackend, audioBackend, cacheDir))`, `initialize()` (page says up to about 10 s; run off the UI thread), `close()`.
- `Conversation` (chat template applied): `engine.createConversation(ConversationConfig(systemInstruction, initialMessages, samplerConfig, tools, automaticToolCalling, thinkingConfig, maxOutputToken))`; `sendMessage` (blocking), `sendMessageAsync` with callback, or returning `Flow<Message>`.
- `Session` (low level, no chat template): `createSession(SessionConfig)`, `generateContent`, `runPrefill`/`runDecode`, `generateContentStream`, `clone()`.
- `SamplerConfig(topK, topP, temperature)`; `ThinkingConfig(enableThinking, thinkingTokenBudget)`.
- Tool calling via `@Tool`/`@ToolParam` or `OpenApiTool`; page mentions constrained decoding for tools.
- Classes seen in the AAR but not described on the pages read: `ResponseFormat`, `EmbeddingEngine`, `LoraConfig`, `SpeculativeDecodingConfig`, `Backend.GOOGLE_TENSOR`, `NoRepeatNgramConfig`, `SuppressTokensConfig`. Their behaviour is UNVERIFIED until used.
- Errors: `LiteRtLmJniException` (native), `IllegalStateException` (lifecycle).

## Backends
CPU, GPU, NPU on Android (`Backend.CPU()`, `Backend.GPU()`, `Backend.NPU(nativeLibraryDir)`). GPU needs two optional `uses-native-library` manifest entries (`libvndksupport.so`, `libOpenCL.so`, both `required=false`). Multi-token prediction on GPU is behind `ExperimentalFlags`. Which backend a given tablet can use is UNVERIFIED until run on it.

## Constraints and limitations
- Library minSdk 24 (AAR manifest, verified). SPIKE-A used 31 for its own reasons not recorded; the product minSdk is 26 (D-013).
- 16 KB page alignment of the arm64 and x86_64 libraries verified (Part 1.3).
- Multimodal and tool use only for models that support them. Empty input throws.
- Cancellation: documented only for `Session` (`cancelProcess()`, session must not be reused after). For `Conversation` it is not stated on the pages read, but `cancelProcess()` exists and worked on the emulator (3.4 s to stop, next request fine). Recheck on a device (Q-002).
- Update 2026-12-22 (Part 2.2, D-020): the 0.21.0 AAR has `ResponseFormat.json`, which worked on the emulator.
- Structured output: no JSON-schema mode is described. Reliability must be measured with the two structured prompts, and the app must validate and retry (Q4 target).
- Stability: Kotlin API labelled Stable by the vendor; MTP behind an experimental opt-in. Licence of the library: not stated on the pages; Apache-2.0 per the licence report (see `docs/licences/dependencies.md`).

## VENDOR performance (not ours; different devices, different conditions)
Examples on flagship phones: Qwen3-0.6B on a Vivo X300 Pro, CPU decode 9 tokens/s, GPU 21; Gemma3-1B on a Galaxy S24 Ultra, CPU 33, GPU 24; Gemma4-E2B on a Galaxy S26 Ultra, CPU 47, GPU 52. These show order of magnitude only. No tablet and no mid-range device is listed.

## Build
Rebuilt on 2026-12-22 with `gradlew.bat -p docs\spikes\code\spike-a assembleDebug assembleDebugAndroidTest`; result recorded in `COMPARISON.md`.
