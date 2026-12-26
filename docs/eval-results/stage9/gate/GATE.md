# Stage 9 gate

2026-12-26. Emulator only. Result: **passed with limits** (D-105).

| Check | Result |
|---|---|
| Build, unit, lint, architecture checks | pass |
| Device tests (`connectedDebugAndroidTest`) | first run: 6 failures, fixed (below); the five modules that failed pass on rerun. Tests that need pushed models skip in the full run |
| Speech reader, microphone, system voice | pass (`:ai:speech`, `:core:voice` device tests) |
| Permissions | 6 (debug and release): the microphone is new, no INTERNET |
| Teaching library, progress file | pass |
| Full evaluation, airplane mode | seed-library and seed-grounded pass; seed-retrieval citations all correct, unanswerable refused 19/20 (baseline 20/20, `rq-unanswerable-12`, as at Stages 5 to 8) |
| Tutor suites, airplane mode | no figure worse than the Stage 5 baseline |
| Diagram sources, speech, offline and interruptions | `../REPORT.md` |

## Found and fixed by the gate
- The new microphone button had no name for a screen reader.
- Adding Diagrams moved Settings from Ctrl+6 to Ctrl+7; the test and checklist now say so.
- Four modules with no device tests of their own had a test package without a runner, which crashed.

Checkpoint: on the emulator, diagrams are made from files with a source sentence on every link from the file, can be
edited, and boxes can be asked about; speech is written down by a local reader and answers are read aloud, all with
airplane mode on. **Not shown:** a tablet or stylus, anyone speaking into the app, a real phone call, battery, how good
the voices sound, or a teacher checking any diagram. The rules find only about half of the labelled links.
