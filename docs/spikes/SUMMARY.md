# Spike summary (Part 0.5, T0.5.5)

Date: 2026-12-21 (status wording updated 2026-12-22 for D-010: device testing is deferred to the Device Validation Round, Part 11.1). One spike produced real numbers; the others are queued in `docs/device-queue.md`. No result below is a tablet result.

| Spike | Assumption | Status | Decision | Evidence |
|---|---|---|---|---|
| A | A small quantized model runs fast and stably on a mid tablet through LiteRT-LM | DEVICE-PENDING (Q-001, Q-002); model downloaded and verified | none yet | [SPIKE-A](SPIKE-A.md): thresholds set, candidates researched, nothing measured |
| B | Real PDFs can be extracted and OCR'd well enough offline | PENDING: real documents (HG-0-4-1); device timing queued (Q-003) | none yet | [SPIKE-B](SPIKE-B.md): thresholds set |
| C | Stylus capture and on-device handwriting recognition are good enough | DEVICE-PENDING (Q-004) | none yet | [SPIKE-C](SPIKE-C.md): thresholds set |
| D | Offline exact maths verification is feasible with a permissive licence | DONE (host JVM) | **GO WITH CONDITIONS** | [SPIKE-D](SPIKE-D.md): 60/60 results, 20/20 injected errors found, 0 false flags, p99 0.2 ms, 42 KB, own code |

## Findings that change the plan
1. **Licence gate gap (fixed).** The Symja CAS is LGPL-3.0, and the licence report's denylist did not flag LGPL. `tools/licence_denylist.txt` now flags LGPL, so a weak-copyleft dependency fails the licence report unless an ADR approves it. The current 134 components pass.
2. **Verification engine is a build, not a buy (Part 6.2).** Plan the in-house exact engine as the default, extended per launch subject, with "cannot verify" as a first-class answer. Part 1.7 (T1.7.6) should still evaluate one permissive broader engine as a fallback.
3. **Android measurements are still owed for SPIKE-D** (emulator now, device later).
4. **Device decisions are deferred (D-010).** SPIKE-A, B and C stay undecided until the Device Validation Round. Stages 1-10 proceed on provider interfaces (R14) so a failed device check changes configuration, not architecture. Accept the risk that a late result (model too slow, OCR too weak, handwriting too poor) forces scope changes at the end.
5. **Candidate runtime and models exist and are permissive on paper**: LiteRT-LM 0.21.0 (Apache-2.0) and several Apache-2.0 models from 0.6 to 2.5 GB. Model licences need confirming from the model files at download time.

## Fallbacks recorded (no no-go so far)
- A: smaller model or context, llama.cpp, tier-based feature reduction; never a cloud fallback.
- B: low-confidence labelling and image view for hard pages.
- C: ink-only notes with on-request analysis of the rendered image.
- D: SymPy runtime (to be measured) or numeric-plus-units checking with an explicit "not verified" label.

## Risk register updates (feeds Part 1.10)
| Risk | Level | Note |
|---|---|---|
| No tablet or stylus available for testing | High | Device checks deferred to one final round (D-010); failures found late. Mitigation: provider interfaces, emulator checks, queue kept runnable. |
| Model speed or memory unacceptable on mid tablet | Unknown until A | Entry-tier tablet may need the 0.6B class only. |
| Real-document extraction quality | Unknown until B | Needs real documents (HG-0-4-1). |
| Copyleft dependency slipping in | Low (control in place) | LGPL now caught by the licence report. |
| Synthetic seed data overstating quality | Medium | Seed set is easy (retrieval recall 1.0); claims need real data. |
