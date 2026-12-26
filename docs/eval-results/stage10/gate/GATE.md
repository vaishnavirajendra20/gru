# Stage 10 gate

2026-12-26. Emulator only. Result: **passed with limits** (D-115).

| Check | Result |
|---|---|
| Build, unit, lint, architecture checks | pass |
| Release build | pass |
| Device tests (`connectedDebugAndroidTest`) | 149 run, 0 failed, 34 skipped (they need model files pushed to the device). Includes the move from database 20 to 21 and backup and restore |
| Permissions | 7 (debug and release): notifications is new, asked only when reminders are turned on; no INTERNET |
| Teaching library, progress file | pass |
| Full evaluation, airplane mode | seed-library and seed-grounded pass; seed-retrieval citations all correct, unanswerable refused 19/20 (baseline 20/20, `rq-unanswerable-12`, as at Stages 5 to 9) |
| Tutor suites, airplane mode | no figure worse than the baseline |
| Recommendation, personalisation, cross-file sets | recommendation 12/12, personalisation 12/12; cross-file: no false warning, 2 of 6 disagreements missed (`../cross-document.txt`) |
| Mastery rules, adaptive choice | `../mastery-sensitivity.txt`, `../adaptive-selection.txt` (simulated students) |

## Found and fixed by the gate
- A test stub in the benchmark module did not have the new method, so its device tests did not compile.

## Tried by hand on the emulator
Backup, change a setting, restore and restart; the progress, revision and file-comparison screens with one small physics
file; the notification permission prompt; Home.

Checkpoint (the app uses earlier sessions to suggest revision and adjust teaching, saying why): the pieces are built and
each is tested on its own. **Not shown:** the whole chain over several real sessions with the model (answer, record,
suggestion, adjusted answer) has not been run on a device; no card, reminder or recent mark was seen arriving from real
use; whether any student understands the screens or learns more (no testing with people); a tablet.
