# :core:ai-api

**Purpose:** Provider interfaces: language model, embedding, reranking, OCR, handwriting, math, speech, optional cloud.

**Public API:** the provider interfaces listed in `docs/architecture/INTERFACES.md`, a contract suite for each, and two fake language-model providers for tests.

**Invariants:** No runtime- or vendor-specific type may cross this API.
