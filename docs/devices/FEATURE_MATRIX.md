# Feature matrix per tier (T1.4.4)

Values: Full, Reduced, Off. **Every cell is DRAFT** until measured in Part 2.10 on real devices (device round). Source: the product specification It will be shipped as versioned data (`feature-matrix` version in `versions.json`) in Part 2.10; the interface must explain a Reduced or Off cell instead of failing silently.

| Feature | Entry | Mid | High | What Reduced means (draft) |
|---|---|---|---|---|
| Language model size and context | Reduced DRAFT | Full DRAFT | Full DRAFT | Smaller model, shorter context, fewer retrieved passages |
| Reranker | Off DRAFT | Reduced DRAFT | Full DRAFT | Reduced: rerank fewer candidates |
| Concurrent models | Off DRAFT | Reduced DRAFT | Full DRAFT | Off: load one model at a time and unload when idle |
| Voice input and output | Reduced DRAFT | Full DRAFT | Full DRAFT | Reduced: push-to-talk, shorter utterances, system voice |
| Handwriting and math recognition | Reduced DRAFT | Full DRAFT | Full DRAFT | Reduced: recognise on pen-up, not live |
| Diagram generation | Off DRAFT | Reduced DRAFT | Full DRAFT | Reduced: simpler diagrams, no regeneration loops |
| Test (question) generation | Reduced DRAFT | Full DRAFT | Full DRAFT | Reduced: fewer questions per request |
| Background indexing speed | Reduced DRAFT | Full DRAFT | Full DRAFT | Reduced: index only while charging or idle |

Rules that do not depend on the tier: document reading, notes, search by keyword, and everything that needs no model stay on at every tier, and every Off cell shows its reason and what the student can still do. Hot devices (thermal status severe) lower one level at run time regardless of tier.

Measurement plan: per cell, run the Suite C performance cases (latency, RAM, thermal) on each tier device; a cell becomes Full only if it meets the Q6 to Q8 targets, Reduced if it meets a relaxed target agreed by the owner, otherwise Off. Until then nothing in the app may promise a feature on a tier.

Part 2.10 (2026-12-23): the harness exists and ran on the emulator only, so no cell has changed. See `docs/eval-results/stage2-benchmark/REPORT.md` and Q-024.

Part 8.10 (2026-12-26): handwriting reading works on the emulator and on a PC (`docs/eval-results/stage8/REPORT.md`). Nothing was measured on a tablet, so the handwriting row stays DRAFT: no tier is promised. Reading is only ever on request, never on pen-up.

Part 9.10 (2026-12-26): voice and diagrams work on the emulator (`docs/eval-results/stage9/REPORT.md`). Nothing was measured on a tablet, so both rows stay DRAFT. Diagrams are drawn by rules and need no model, so "Off" on an entry tier would only apply to the model's extra links.

Part 11.2 (2026-12-26): the models screen shows each feature as full, reduced or off with a reason (feature F-004), worked out from the files on the device and what the device can run, not from the table above, which stays DRAFT and is promised nowhere.

Part 11.3 (2026-12-26): no cell changed; nothing was measured on a tablet (`docs/eval-results/stage11/PERF.md`).
