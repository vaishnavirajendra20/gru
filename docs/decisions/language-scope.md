# Language scope decision (D-004)

Product specification: section 1A.3. Owner choice recorded 2026-12-22 (in chat).

## Options offered
| Option | What it means | Cost |
|---|---|---|
| **English only** | UI, documents, tutoring and speech all English | One language to test per component |
| English plus one | One extra language for UI and questions | Doubles datasets and component tests (embedding, OCR, handwriting, speech) |
| Multilingual | Several languages | Largest cost; small on-device models are weakest here |

Recommendation: English only for the first release.

## Decision
**English only.**

| Scope | Supported in the first release |
|---|---|
| UI | English |
| Document language | English (including mathematical and chemical notation) |
| Tutoring language | English |
| Speech input (speech-to-text) | English |
| Speech output (text-to-speech) | English |
| Handwriting | English text plus mathematical notation |

Anything else is **unsupported and disclosed**, not silently degraded (master 1A.3). If the app detects a document or question in another language it says so and still tries only when the selected component can handle it, labelled as unverified.

## Per-component language test plan
Each component is tested in English on its own dataset before it is declared supported. Non-English is recorded as "not tested".

| Component | English test | Dataset / method | Stage |
|---|---|---|---|
| Language model | Explain, test generation, grading, schema-valid output | Strategy and structured-output sets (`datasets/`) | 5, 7 |
| Embedding model | Retrieval recall@5, MRR | Retrieval gold set (Q1) | 3.5, 3.10 |
| Full-text search | Keyword search on English text | Retrieval gold set | 3.6 |
| OCR | Character and word error on English scans | Scanned-page set (needs HG-0-4-1 documents) | 3.2 |
| Handwriting recognition | Character and word error per handwriting style | Handwriting set (Q10) | 8.x |
| Math handwriting | Symbol and expression accuracy | Math handwriting set | 8.5 |
| Speech-to-text | Word error rate on English science vocabulary | Spoken-question set | 9.7 |
| Text-to-speech | Intelligibility of science terms and numbers | Listening checklist | 9.9 |
| UI text | No hard-coded strings; English strings in resources | Lint | all |

## Consequences
- All user-visible text lives in Android string resources, so a later language is a resource and dataset task, not a rewrite.
- A non-English or mixed-language document produces a visible "language not supported" notice.
- Right-to-left and non-Latin script support is out of scope for the first release (the layout must not hard-code left-to-right where cheap to avoid).
