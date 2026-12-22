# :core:reliability

**Purpose:** The layer between features and a model (plan section 3A): prompt submission and budget, token batching, schema validation, bounded retries, verification passes, fallbacks, metrics and the guard for untrusted text.

**Public API:** `PromptRunner`, `PromptSpec`, `Prompts`, `SamplingPreset`, `batchTokens`, `SchemaValidator`, `StructuredGenerator`, `VerificationPass`, `verify`, `Verified`, `Criticality`, `Fallback`, `ReliabilityMetrics`, `PromptGuard`.

**Invariants:** Prompts are versioned files (`src/main/resources/prompts/<id>@<version>.txt`); a changed prompt is a new version. A session is closed however a reply ends. Tier A results (grades, citations, numeric answers, memory writes) are stored only as `Verified`. Document, OCR and handwriting text enters a prompt only through `PromptGuard`.
