# Retrieval comparison (Part 2.13, T2.13.3)

Date: 2026-12-23. **EMULATOR-ONLY** unless marked HOST-ONLY. Test: `benchmark/.../RetrievalComparisonTest.kt` (app code on the device); sets: `seed-docs` v1 and `seed-retrieval` v1 (synthetic, unreviewed). Model: all-MiniLM-L6-v2 int8.

## Short passages (50 passages, one per page, 100 answerable questions)
| Search | recall@1 | recall@3 | recall@5 | MRR | ms per query |
|---|---|---|---|---|---|
| Keyword (FTS5) | 0.93 | 1.00 | 1.00 | 0.962 | 1.2 |
| Vector | 1.00 | 1.00 | 1.00 | 1.000 | 5.9 |
| Hybrid (rank fusion) | 0.98 | 1.00 | 1.00 | 0.990 | 7.7 |

- App vectors against the model run on the PC: cosine 1.000 on 3 texts. The tokenizer matches the reference ids on the unit-test cases.
- Embedding 50 passages took 0.8 s. Process memory grew by about 67 MB with the model open (includes the test's database work).
- Top similarity: answerable questions 0.43 or more (median 0.68); unanswerable ones median 0.29, maximum 0.47. No floor separates them fully.

## Longer chunks (HOST-ONLY, same questions, passages packed together)
| Chunk size (characters) | chunks | right first | top score, answerable (min / median) |
|---|---|---|---|
| 200 | 56 | 98/100 | 0.41 / 0.69 |
| 400 | 26 | 96/100 | 0.33 / 0.60 |
| 600 | 18 | 92/100 | 0.31 / 0.57 |
| 1200 | 12 | 92/100 | 0.29 / 0.50 |

Fewer chunks make "right first" easier, so the fall in similarity is the clearer signal. Chunks were cut to 500 characters.

## In the app, with a two-page sample PDF
"letter for an unknown number" finds the passage about variables. "zebra" finds nothing. **"removing brackets" does not find the distributive property** (similarity 0.13: it shares its chunk with two other topics, and uses other words); it returns weak matches about cancelling and elimination instead.

## Choice
Hybrid. On this set vector search alone did better (by 2 questions in 100). Hybrid is kept because exact terms, names and formulas are what keyword search is good at and this set does not test them. That is a judgement, not a measurement.

## Limits
Short synthetic passages with questions written from them; no real textbook; no device timing or memory; the 0.25 similarity floor and the 500-character size are drafts.
