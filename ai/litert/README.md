# :ai:litert

**Purpose:** LiteRT-LM language model provider.

**Public API:** `LiteRtLanguageModelProvider`. Instrumented test: push a `.litertlm` file to `/data/local/tmp/gru-model.litertlm`, then `gradlew :ai:litert:connectedDebugAndroidTest`.

**Invariants:** Implements core:ai-api only. Depends on core:common, core:model and core:ai-api.
