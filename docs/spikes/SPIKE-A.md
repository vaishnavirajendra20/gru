# SPIKE-A - Local language model on a tablet

Status: DEVICE-PENDING (queue entries Q-001, Q-002; D-010) | Opened: 2026-12-21 | Part 0.5, task T0.5.1. Model Qwen3-0.6B approved, downloaded and checksum-verified; spike app builds; runs in the Device Validation Round.
Decision: NOT YET MADE. No numbers exist. Nothing below is a measurement.

## Question
Can a small quantized model run offline on a mid-tier Android tablet through LiteRT-LM fast enough and stably enough to be the app's tutor engine (rules R3, R14, R15)?

## Method (when unblocked)
1. Throwaway app under `docs/spikes/code/spike-a/` using LiteRT-LM (`com.google.ai.edge.litertlm:litertlm-android` 0.21.0, Apache-2.0, aar 9.8 MB, from Google Maven; versions listed 2026-12-21).
2. Load one model file from device storage (pushed over adb, never bundled), run the fixed prompt set below, 10 consecutive runs, record metrics. Then repeat for the second model if the first passes.
3. If time allows, repeat with llama.cpp (JNI) for comparison.
4. Report accelerator in use (CPU, GPU, NPU) and device facts from `:benchmark`'s device info.

Fixed prompt set (10): 5 grounded questions (passage plus question from `seed-retrieval/v1`: ids `rq-algebra-basics-p02-2`, `rq-mechanics-p05-2`, `rq-atoms-bonding-p06-1`, `rq-reactions-moles-p05-2`, `rq-energy-electricity-p08-2`), 3 explanations (quadratic formula, Newton's second law, covalent bond), 2 structured-output prompts (`so-001`, `so-021`). Greedy decoding, max 256 new tokens.

## Candidate models (public metadata read 2026-12-21; NOT downloaded)
| Model file | Size | Licence per model card | Why |
|---|---|---|---|
| `litert-community/Qwen3-0.6B` : `Qwen3-0.6B.litertlm` | 614 MB | Apache-2.0 | Smallest realistic first test; entry-tier candidate |
| `litert-community/gemma-4-E2B-it-litert-lm` : `gemma-4-E2B-it.litertlm` | 2482 MB | Apache-2.0 | Likely quality/size sweet spot for the mid tier |
| `litert-community/Qwen2.5-1.5B-Instruct` : q8 `.task` | about 1.6 GB | Apache-2.0 | Middle option |
| `litert-community/Phi-4-mini-instruct` : q8 `.litertlm` | 3910 MB | MIT | Larger, high-tier candidate |
Licences are as stated on the Hugging Face model cards; verify the model's own licence text at download time (Part 1.6 records it).

## Metrics
Load time, time to first token (TTFT), tokens per second (decode), peak RAM (VmHWM), accelerator, OOM kills in 10 consecutive runs, answer sanity (grounded questions answered from the given passage), JSON validity of the two structured prompts.

## Pass/fail thresholds (set BEFORE running)
| Metric | Go | Go with conditions | No-go |
|---|---|---|---|
| TTFT on the mid tablet (about 8 GB) | 5 s or less | 5-10 s | over 10 s |
| Decode speed | 5 tokens/s or more | 3-5 tokens/s | under 3 |
| OOM kills in 10 consecutive runs | 0 | 0 but peak RAM over 60% of device RAM | 1 or more |
| Load time | 15 s or less | 15-30 s | over 30 s |
| Grounded answers correct (of 5) | 4 or more | 3 | under 3 |
| Structured prompts valid JSON (of 2) | 2 | 1 | 0 |

A result from the owner's Galaxy M55 phone is labelled PHONE and cannot satisfy the "mid tablet" rows; it can only support "go to the next step".

## Raw results
None. Blocked.

## Fallback if the result is no-go
Smaller model or lower context; llama.cpp runtime; reduce tutor features per tier (plan section 3B); no cloud fallback (rule 6, product principle).

## Follow-ups
Gate files `docs/human-gates/HG-0-5-1.md` (download approval) and `docs/human-gates/HG-0-3-1.md` (tablet).
