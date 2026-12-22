# :core:reliability

**Purpose:** The layer between features and a model: prompt submission, context budget, token batching. Schema validation, bounded retries, verification passes, fallbacks and metrics arrive in Part 2.7.

**Public API:** `PromptRunner`, `PromptSpec`, `PromptRef`, `Prompts`, `SamplingPreset`, `batchTokens`.

**Invariants:** Prompts are versioned files (`src/main/resources/prompts/<id>@<version>.txt`); a changed prompt is a new version. A session is closed however a reply ends. Critical results (grades, citations, numeric answers, memory writes) never rely on one unchecked generation.
