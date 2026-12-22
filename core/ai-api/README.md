# :core:ai-api

**Purpose:** Provider interfaces: language model, embedding, reranking, OCR, handwriting, math, speech, optional cloud.

**Public API:** `LanguageModelProvider`, `ModelSession`. Other providers are added with the parts that implement them.

**Invariants:** No runtime- or vendor-specific type may cross this API.
