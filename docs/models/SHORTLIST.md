# Language model shortlist (Part 1.6, T1.6.4)

Date: 2026-12-22. Status: **PROVISIONAL**. All quality results are HOST-ONLY (PC, Ollama, GGUF Q4_K_M, one greedy run, small project-written task set, UNREVIEWED keys). No model has been measured on a phone or tablet (D-010, queue Q-014), and the app's primary runtime uses `.litertlm` builds, which may be quantized differently and have not been tested.

## Shortlist per tier
| Tier (D-014) | Pick | GGUF size | Why | Known weaknesses |
|---|---|---|---|---|
| Entry (under 6.5 GB RAM) | Qwen3.5 0.8B | 533 MB | Grounded 20/20 with 20/20 citations; follows instructions 10/10 | Refuses only 8/20 unanswerable questions (12/20 counting own wording); 2 of 8 hints leak the answer; grading over-awards 5/12; 5/10 questions well formed |
| Mid (6.5 to 10.5 GB) | Qwen3.5 2B | 1281 MB | Grounded 20/20, citations 20/20, refusals 20/20 with none wrong; maths solve 20/20; grading 25/27 | Finds the wrong step in only 4/10; generated question keys wrong in 4 of 10 (hand check) |
| High (10.5 GB and up) | Gemma 4 E2B (provisional) | 3107 MB | Grounded, citations and refusals all 20/20; instructions 10/10; 10/10 question keys correct (hand check); grading 25/27 | Long maths working (see below); 2.4 times the size of the mid pick; licence point open |

High-tier candidates Qwen3.5 4B and Gemma 4 E4B were **not downloaded or tested**; the high pick can change.

## Results
Raw answers: `docs/models/results/*.json`. Passed/total.

| Task | Qwen3.5 0.8B | Qwen3.5 2B | Gemma 4 E2B | LFM2.5 1.2B | Qwen3 0.6B Q4 | Qwen3 0.6B Q8 | Qwen2.5 3B (ref) |
|---|---|---|---|---|---|---|---|
| instructions | 10/10 | 9/10 | 10/10 | 10/10 | 10/10 | 9/10 | 8/10 |
| grounded correct | 20/20 | 20/20 | 20/20 | 18/20 | 20/20 | 20/20 | 8/20 |
| grounded citation | 20/20 | 20/20 | 20/20 | 5/20 | 16/20 | 14/20 | 9/20 |
| abstain (exact phrase) | 8/20 | 20/20 | 20/20 | 1/20 | 1/20 | 2/20 | 20/20 |
| wrong abstention (lower is better) | 0/20 | 0/20 | 0/20 | 0/20 | 0/20 | 0/20 | 12/20 |
| JSON prompted | 27/50 | 41/50 | 42/50 | 33/50 | 3/50 | 35/50 | 30/50 |
| JSON constrained | 50/50 | 50/50 | 50/50 | 50/50 | 49/50 | 50/50 | 50/50 |
| maths solve | 17/20 | 20/20 | 15/20 (1) | 19/20 | 16/20 | 20/20 | 20/20 |
| maths find error | 5/10 | 4/10 | 5/10 | 6/10 | 3/10 | 5/10 | 8/10 |
| hints without leak | 6/8 | 8/8 (2) | 8/8 | 8/8 | 6/8 | 8/8 | 8/8 |
| questions well formed | 5/10 | 7/10 | 10/10 | 10/10 | 3/10 | 2/10 | 7/10 |
| grading points | 21/27 | 25/27 | 25/27 | 22/27 | 22/27 | 18/27 | 23/27 |
| grading false full marks (lower) | 5/12 | 1/12 | 2/12 | 4/12 | 1/12 | 1/12 | 0/12 |

(1) All 5 failures were cut off at the 400-token limit before the final line. Re-asked with 1500 tokens, all 5 were correct (419 to 505 tokens). On a device that length costs time and battery.
(2) By hand, one "hint" states the derivative of each term, which gives the answer away; the pattern check missed it.

## Licence verdicts
| Model | Licence | Redistribute through the model catalogue? | Verdict |
|---|---|---|---|
| Qwen3.5 0.8B, 2B | Apache-2.0 (Hugging Face card tag; repo LICENSE file not read) | Yes, with licence copy, notices and a statement of modifications | OK to shortlist |
| Gemma 4 E2B | Apache-2.0 (card and Google's Gemma 4 licence page, read 2026-12-22) | Same Apache-2.0 conditions | OK to shortlist, one point OPEN: Google's Gemma Prohibited Use Policy (dated 2024-02-21, names no version) is not referenced by the Gemma 4 card or licence page; whether it applies is UNVERIFIED. Check before release. |
| LFM2.5 1.2B | LFM Open License 1.0 | Revenue limit: no commercial licence at USD 10M annual revenue or more | Not shortlisted (also abstains 1/20) |
| Qwen2.5 3B | Qwen Research License | Non-commercial only | Reference only |
| Qwen3 0.6B | Apache-2.0 | Yes | Not shortlisted: abstention 1-2/20 |

## What the app must do, whatever the model
- Decide abstention from retrieval scores as well; do not rely on the model (the entry model needs this).
- Use constrained decoding for all structured output (49-50/50 for every model, against 3-42 prompted).
- Verify maths with the in-house engine (D-009); no shortlisted model reliably finds a wrong step.
- Check generated questions before showing them (unique options, key verified).

## Still to measure
Time to first token, tokens/s, RAM, battery and thermal per tier, and the `.litertlm` builds (queue Q-014). Licences of the exact `.litertlm` files must be re-read when chosen.
