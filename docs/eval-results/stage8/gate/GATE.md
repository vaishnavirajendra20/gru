# Stage 8 gate

2026-12-26. Emulator only. Result: **passed with limits** (D-095).

| Check | Result |
|---|---|
| Build, unit, lint, architecture checks | pass |
| Device tests (`connectedDebugAndroidTest`) | pass; the two handwriting reading tests skip there, and were run by `tools/hw_device_check.py` |
| Reading words and maths in airplane mode | pass (30 lines, 10 formulas) |
| Permissions | 5, no INTERNET |
| Teaching library, progress file | pass |
| Full evaluation, airplane mode | seed-library and seed-grounded pass; seed-retrieval citations all correct, unanswerable refused 19/20 (baseline 20/20, `rq-unanswerable-12`, as at Stages 5 to 7) |
| Tutor suites, airplane mode | no figure worse than the Stage 5 baseline |
| Handwriting quality | `../REPORT.md` |

Checkpoint: writing on a drawing, choosing it and having it read, corrected and checked works on the emulator, and the strokes are unchanged by any of it. **Not shown:** a stylus, a tablet, anyone's real writing, or answers from a tutor model on handwritten words. Q10 is only partly met: wrong maths lines are mostly not flagged.
