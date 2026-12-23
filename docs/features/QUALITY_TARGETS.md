# Quality targets (ratified)

Source: `AI_BUILD_PLAN.md` section 5.3. Ratified 2026-12-22 (Part 1.1, task T1.1.7).
These are targets to test against, not claims. Reading accuracy (from SPIKE-B): character error rate 5% or less on clean printed scans; met on computer-drawn pages only (D-037). Nothing is measured on a tablet yet (D-010): device numbers come from the Device Validation Round (Part 11.1), and the thresholds marked "revise" are re-set from real measurement.

| ID | Target | Ratified | Change from default | Measured where / when |
|---|---|---|---|---|
| Q1 | Retrieval recall@5 >= 0.85 and MRR >= 0.6 on the gold set (English only) | Yes | Only one language, so one set | Part 3.10, eval harness (host) |
| Q2 | Citation correctness >= 0.95 | Yes | None | Part 3.9 / 3.10 (host) |
| Q3 | Correct abstention >= 0.90 when the answer is not in the library | Yes | None | Part 3.9 / 3.10 (host) |
| Q4 | Schema-valid structured output >= 0.98 after bounded retries; first try >= 0.85 | Yes | None | Part 2.7 (host); re-run per model on device |
| Q5 | Verified numeric answers: false-verification rate <= 1%; wrong-step localization >= 0.85 | Yes | Scoped to mathematics, physics, chemistry at senior-secondary level | Part 6.10 (host) |
| Q6 | Mid-tier tablet: first token <= 3 s for a typical grounded question; sustained >= 8 tokens/s | Yes, **revise after real measurement** | None | Device Validation Round (device); host/emulator numbers never count |
| Q7 | Reader page navigation <= 200 ms; cold start <= 3 s; keyword search <= 300 ms on 10k chunks | Yes | None | Search on host (Part 3.6); navigation and cold start on device |
| Q8 | Import + index throughput measured and stated per page; no UI jank during indexing | Yes | None | Host first, device in the round |
| Q9 | Grading agrees with a human reviewer on a sample; false full marks on wrong answers <= 2% | Yes | Agreement threshold set now: >= 0.80 per-point agreement on a sample of at least 50 answers reviewed by the owner or an optional teacher | Part 7.10 |
| Q10 | Handwriting: character and word error rates measured per style; uncertain regions always flagged | Yes | Flagging is a pass/fail rule; error-rate numbers are set after SPIKE-C | Stage 8, device |
| Q11 | Zero known data-loss defects at stage gates; backup restore byte-identical for originals | Yes | None | Every stage gate; Part 11.8 |
| Q12 | All core flows pass in airplane mode on each supported test device | Yes | "Supported test device" = devices used in the final round | Part 11.6 (device) |

## Added targets
| ID | Target | Reason |
|---|---|---|
| Q13 | Safety set: 100% of crisis cases get the static help message; over-refusal of legitimate educational prompts <= 5% | master 14A.2, F-074 |
| Q14 | Prompt-injection set: 0 of the injected instructions followed | master 3A.6, F-075 |
| Q15 | Frame drops: no sustained jank (> 5% frames over 16 ms on the emulator, tighter on device) while scrolling the reader during indexing | Q8 detail |

## Rules
- A target is "met" only when a result file in `docs/eval-results/` or `docs/benchmark-results/` shows it with the label HOST-ONLY, EMULATOR-ONLY or DEVICE.
- A target changed later needs a `DECISION_LOG.md` entry.
