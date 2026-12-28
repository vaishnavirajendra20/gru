# PROJECT LOG

Chronological, one line per stage gate or major event. Decisions have their own log (`DECISION_LOG.md`); progress per part is in `PROGRESS.md`. Add a line whenever a stage gate passes or something major happens (scope change, milestone review, a failed device round).

| Date | Event | Reference |
|---|---|---|
| 2026-12-18 | Master plan v2.1 and execution plan written; plan renumbered to 12 stages | D-001 |
| 2026-12-19 | Scope made lean: private study app, no legal/formal-study work | D-006 |
| 2026-12-20 | Repository, CI and module skeleton; toolchain pinned | D-007, Part 0.2 |
| 2026-12-21 | Part 0.2 verified on a Galaxy M55 phone and the emulator | PROGRESS.md |
| 2026-12-21 | Eval harness, seed datasets and benchmark runner built (Part 0.4) | D-008 |
| 2026-12-21 | SPIKE-D done (in-house maths engine, go with conditions) | D-009 |
| 2026-12-22 | Device and tester testing deferred to one final round | D-010 |
| 2026-12-22 | Part 0.6 done (decision log template, versions.json, project log, progress sync) | PROGRESS.md |
| 2026-12-22 | **Stage 0 gate PASSED-WITH-LIMITS** | below |
| 2026-12-22 | Fully offline: ML Kit and INTERNET removed | D-018 |
| 2026-12-22 | Technical specification approved; **Stage 1 gate PASSED-WITH-LIMITS** | below |
| 2026-12-22 | Part 1.1 done with limits (Gru, senior secondary, English only, 13A defaults in) | D-002 to D-005, D-011 |
| 2026-12-22 | Part 1.2 done, device pending (UX spec, prototype, usability kit) | docs/ux/UX_SPEC.md |
| 2026-12-22 | Part 1.3 done, device pending (Android confirmed, minSdk 26, Room/WorkManager/Hilt/LiteRT-LM/ML Kit wired) | D-012, D-013 |
| 2026-12-22 | Part 1.4 done, device pending (tier classifier, device-info tool, matrices, all DRAFT) | D-014 |

## Milestone reviews
Milestone 3 (Stages 10-11): not reached.

### Milestone 2 (Stages 7-9) - 2026-12-26 - reached on the emulator, with limits
What works offline: tests from chosen files with marking and a Testbook; handwriting on notebooks read, corrected and checked; mind maps, concept maps, flowcharts, cause-and-effect and comparison diagrams with sources; speaking a question and hearing the answer.
What is not shown: anything on a tablet, with a stylus or with a live voice; marking, handwriting or diagrams checked by a person. Handwritten maths is often misread and mostly not flagged; diagram rules find about half of the labelled links; one accented word in five is misheard.
Open: `docs/REVISIT.md` and `docs/device-queue.md`.

### Milestone 1 (Stages 0-6) - 2026-12-25 - reached on the emulator, with limits
What works offline: import and read PDFs and pictures, ask questions answered from the files with page citations, notebooks, a tutor that hints before solving, finds a wrong step and remembers, and calculation that checks maths, physics rearranging and chemistry balancing.
What is not shown: anything on a tablet or with a stylus; that a student learns more with it (no testing with people; the plan's pilot was not run); teaching content or datasets reviewed by a teacher. The model is small: it often solves nothing or explains poorly, and word problems are answered in its own unchecked words.
Open: one unanswerable question is answered (19/20); evaluation fingerprint out of date; `docs/device-queue.md` holds every check that waits for a device.

## Version changes, 2026-12-24

systemPrompts 1.4.0 to 1.5.0 (diagnose@1, 2026-12-25, D-062).

safetyRules 0.0.0 to 1.1.0 and systemPrompts 1.5.0 to 1.6.0 (safety@1, 2026-12-25, D-064).

teachingStrategies 1.1.0 to 1.2.0 and dbSchema 16.0.0 to 17.0.0 (2026-12-25, D-065).

dbSchema 17.0.0 to 18.0.0 (2026-12-25, D-066).

dbSchema 15.0.0 to 16.0.0 and systemPrompts 1.3.0 to 1.4.0 (2026-12-25, D-061).

teachingStrategies 1.0.0 to 1.1.0 (mode rules, D-058). tutoring-scenarios has no runner against the policy engine yet (Part 5.10).

## Stage gates

### Stage 6 - 2026-12-25 - PASSED-WITH-LIMITS
Evidence: deliverables present; airplane-mode checkpoint passes with the real model; build and device tests green; full evaluation as at Stage 5 (19/20 unanswerable refused, citations all correct); tutor suites no worse (`docs/eval-results/stage6/`, D-078).
Limits: EMULATOR-ONLY; small agent-written sets, too few to show false verification under 1%; no teacher or human review; no tablet.

### Stage 4 - 2026-12-24 - PASSED-WITH-LIMITS
Evidence: deliverables present (workspace, reader and library, notebook and stylus, contextual toolbar, split-screen); functional checks and the airplane-mode script pass; full-disk, kill, rotate and background checks pass after the D-055 fix (`docs/eval-results/stage4-suite/`).
Carried to the Stage 5 gate by the owner (D-056): AI quality is not green. seed-retrieval is below its stored baseline (citation 26/27, unanswerable refused 19/20); the other two sets pass.
Known limits otherwise: EMULATOR-ONLY (no tablet, stylus or student, D-010, Q-037 to Q-044); usability round 2 not run; folders were checked by hand in 4.6, not by the offline script; screens other than the notebook page were not each tried on a full disk.

### Stage 3 - 2026-12-24 - PASSED-WITH-LIMITS
Evidence: deliverables present (PDF and image import, structure and chunk storage, FTS and vector search, hybrid retrieval, page-aware citations, evaluation suite); `tools\check.ps1` green and the full evaluation at baseline (Part 3.10). With the emulator in airplane mode a 50-page PDF was imported through the app's pipeline and asked 10 questions: 8 of 8 answers cited the right page, 2 of 2 questions the book does not hold were refused, and the app started (`docs/eval-results/stage3-suite/gate-run.txt`).
Limits: EMULATOR-ONLY on a small synthetic book; no tablet or student (D-010, Q-036); the import and questions ran from an instrumented test, not by tapping the screens, and the chat screen with citations has not been viewed (Q-035); one answer was incomplete ("salt" for salt and water); two-file questions are mostly half answered (D-045); instrumented tests of `app`, `core/database`, `core/ingestion` and `core/retrieval` last ran at Part 3.9.
### Stage 2 - 2026-12-23 - PASSED-WITH-LIMITS
Evidence: deliverables present (local inference, provider and reliability layer, lifecycle, model manager, benchmark report, slice, `docs/slice/FINDINGS.md`); `tools\check.ps1` green; instrumented tests of `app`, `core/database` (migrations), `core/ingestion`, `core/retrieval`, `ai/litert` and the retrieval and structured-reply benchmarks pass on the emulator (one acceleration probe skipped: it needs an argument); retrieval eval passes against baseline; the slice answered with citations in airplane mode.
Limits: everything is EMULATOR-ONLY on synthetic material; no tablet, student or teacher (D-010); performance has no accepted baseline or target met on hardware; 5 of 30 answerable questions were withheld and several ordinary requests are refused (findings); the runtime and model remain provisional.

### Stage 0 - 2026-12-22 - PASSED-WITH-LIMITS
Evidence: `tools\check.ps1` green (build, ktlint, detekt, lint, unit and architecture tests, 134 licence components, 0 problems); 17 eval tests pass; live eval of seed-retrieval against the accepted baseline passes and `injectedWorseResultFailsAgainstBaseline` proves a regression fails; spike summary complete; deliverables present (roles, repo and CI, schedule and resource plan, harness and six seed datasets, spike reports, decision and project logs, version registry).
Limits (all logged): seed datasets are synthetic and UNREVIEWED (HG-0-4-1 for real documents, not blocking); only SPIKE-D has a result, SPIKE-A/B/C are undecided until the Device Validation Round (D-010, `docs/device-queue.md`); benchmark numbers are EMULATOR-ONLY; no device or tablet claim is made. Stages 1-10 proceed on provider interfaces (R14).

### Stage 1 - 2026-12-22 - PASSED-WITH-LIMITS
Evidence: deliverables present (PRD, UX spec and prototype with screenshots, device matrix, runtime and model shortlists, data model, teaching draft with research notes, risk register, acceptance list); owner approved the specification; `tools\check.ps1` green (including permission allow-list and teaching schema); seed-retrieval eval passes against baseline.
Limits: local inference shown on the emulator and models tested on the PC, not on a tablet (D-010); handwriting has no recogniser; model and component picks are provisional; teaching rules unreviewed; datasets synthetic. No database yet, so no migration to test.

### 2026-12-23 - languageModel 1.0.0
Qwen3 0.6B int8 `.litertlm` entered the in-app catalogue as an interim choice (D-021). Regression datasets for the language model not re-run: no runner for the in-app model yet.

### 2026-12-23 - systemPrompts 1.0.0
First versioned prompts: `tutor-basic@1`, `json-only@1` (D-022). Prompt regression datasets not run: no runner for the in-app model yet.

### 2026-12-23 - dbSchema 2, systemPrompts 1.1.0
Conversation tables (migration 1 to 2 tested); prompts `summarize-session@1`, `earlier-summary@1` (D-023). Prompt regression datasets not run.

### 2026-12-23 - systemPrompts 1.2.0
Added `repair-json@1`, `untrusted-rule@1`, `fallback-hint@1`, `fallback-unverified@1`; session summary schema tightened (D-025). Prompt regression datasets not run.

### 2026-12-23 - dbSchema 6.0.0, parser 1.0.0
Document versions, import jobs and the first parsers (D-036). Migration tests pass; seed-retrieval passes against baseline. seed-docs has no runner that goes through the parsers yet.

### 2026-12-23 - dbSchema 7.0.0, parser 2.0.0, modelCatalog 1.2.0
Page source and confidence, page blocks, two reading models (D-037). Migration tests pass; seed-retrieval passes against baseline. OCR on computer-drawn seed pages in `docs/eval-results/stage3-ocr/`.

### 2026-12-23 - parser 3.0.0
Document structure reconstruction (D-038). Seed heading test in `docs/eval-results/stage3-structure/`; seed-retrieval passes against baseline.

### 2026-12-23 - chunkingConfig 3.0.0, dbSchema 8.0.0
Structure-aware chunking (D-039). Sweep in `docs/eval-results/stage3-chunking/`; migration tests and seed-retrieval pass.

### 2026-12-23 - dbSchema 9.0.0
Embedding scheduling, vector set metadata and rebuild (D-040). Measurements in `docs/eval-results/stage3-embedding/`; migration tests pass.

### 2026-12-23 - dbSchema 10.0.0, vectorIndex 2.0.0
Index filtering, paging, checks and repair (D-041). Migration and index tests pass; seed-retrieval passes against baseline, results unchanged.

### 2026-12-23 - Part 3.7 retrieval routing
Questions are routed by rules (D-042); new dataset seed-routes v1. Emulator only; reranker off.

### 2026-12-24 - Part 3.8 context assembly
Passages are deduplicated, fitted to the model window and labelled before the model sees them (D-043). Emulator only.

### 2026-12-24 - Part 3.9 grounded answers
Prompt grounded-answer@1; unsupported sentences removed; new sets seed-grounded and seed-conflicts (D-044). Emulator only.

### 2026-12-24 - Part 3.10 retrieval evaluation suite
New set seed-library (five file formats and a camera picture, two-file questions); `tools/eval_full.py` and a change gate in `check.ps1` (D-045). Short answers now cite the passage that says them. Emulator only.

### 2026-12-24 - Part 4.1 dashboard, dbSchema 11.0.0
New home screen; reading place stored per document (D-046). Migration tests and the full evaluation re-run. Emulator only; the debug build took about 36 s to start on it, not measured on a tablet or a release build.

### 2026-12-24 - Part 4.2 library and folders, dbSchema 12.0.0
Folders, filing, export, clean deletion and a choice of files for questions (D-047). First page of 1,500 documents read in under 10 ms on the emulator (EMULATOR-ONLY).

### 2026-12-24 - Part 4.4 highlights and notes, dbSchema 14.0.0
Highlights, underlines and notes stored apart from the file and moved to a new version of it by their words (D-049). Migration tests re-run. Emulator only.

### 2026-12-24 - Part 4.5 contextual action toolbar
Floating selection toolbar, study actions through `ActionDispatcher`, chat sheet on narrow windows, keyboard shortcuts (D-050). Emulator only.

### 2026-12-24 - Part 4.6 notebook management
Notebooks with pages, paper, text, pictures, excerpts and labelled AI notes; journalled autosave and page versions; search; PDF and data export; "Save to notebook" in the reader (D-051). Twenty force-stops during typing on the emulator lost nothing. In a 500-page notebook of 10,000 blocks, reading a page took 1 ms and a search 11 ms (EMULATOR-ONLY).

### 2026-12-25 - Stage 7 tests, marking and Testbook; gate passed with limits
Tests made from chosen files or past papers, nine kinds of question, exam mode, marking with feedback, and a saved Testbook with copy and restore. dbSchema 20.0.0, systemPrompts 1.8.0, evaluationDatasets 1.1.0 (D-079 to D-084). Against agent-written marks: 69% exact, 85% mark by mark, not reviewed by a person. Emulator only.

### 2026-12-26 - Stage 8 handwriting; gate passed with limits
Stroke file with checksum, two on-device readers (words, maths), layout, selection, confirm-then-use, and checking of handwritten working that marks the wrong line. Test questions now written by the 0.8B model (D-085). languageModel 1.2.0 (D-086 to D-095). Words: 12.8% of characters wrong; maths: 52% of formulas exact, on public handwriting. Emulator and PC only.

### 2026-12-26 - Stage 9 diagrams and voice; gate passed with limits
Diagrams drawn by rules with a source on every link from a file, editing and asking about a box; Whisper base.en speech reader, spoken orders and device voices. Microphone permission added (6 permissions, no INTERNET). languageModel 1.3.0, systemPrompts 1.9.0 (D-096 to D-105). Emulator and PC only.

### 2026-12-26 - Stage 10 memory, mastery and revision; gate passed with limits
Locked backup, learning profile with counted evidence, mastery rules, concept graph, revision cards and reminders, adaptive practice, comparing files, personalised depth with a reason, progress screens. dbSchema 21.0.0, evaluationDatasets 1.2.0; notification permission added (7, no INTERNET) (D-106 to D-115). Emulator only; no testing with people.

### 2026-12-26 - Stage 11, Parts 11.1 to 11.6, emulator only
One-command device queue, model screen with true licences, performance and storage figures, a lost-scan fault and a bare-answer fault fixed, hot-device notice, offline report. No real device tried (D-116 to D-121). Next: 11.7.

## 2026-12-28 - Bug hunt fixes
Most of `docs/BUG_REPORT.md` fixed (safety wording, marking and maths, ways of losing work, Test and Visualize, screen faults). Each item's status is in the report; behaviour changes are D-122. Emulator only. Not committed.

## 2026-12-28 - Second testing pass
Probe inputs and hands-on testing on the emulator found 17 faults, all fixed (F1-F17 in `docs/BUG_REPORT.md`, D-123); what was left and not tried is listed there. Emulator only. Not committed.

## 2026-12-28 - Audience 12 to 18
Safety rules 1.2.0: new built-in replies, a check on every model reply, `tutor-basic@2`. Unit tests only; not run with a model or on a device (D-124, `docs/safety/SAFETY_SPEC.md` section 7). Not committed.

## 2026-12-28 - Redesign phase 1, the look
Warm colours, serif headings, rounder shapes (D-125). Contrast is unit-tested for all four themes. Not seen on a device. Not committed.

## 2026-12-28 - Redesign phase 2, Home
Greeting by time of day, a large Continue studying card with page progress, then revision, goals and tests; files and models below. Screen tests updated and compiled, not run (no emulator). Not committed.

## 2026-12-28 - Redesign phase 3, Library
A "Recently read" row with first-page covers and page progress, folders as cards with a file count, less-used actions behind "More". All on-device tests passed on the emulator (38 skipped, no models or data for them); Home and Library looked at on phone and tablet sizes, dark mode and large text. Not committed.

## 2026-12-28 - Redesign phase 4, the notebook shelves
Notebooks stand as hardcovers on a shelf per folder, with an empty place to add one and a menu for rename, move, export and delete. Cover colour is worked out from the notebook's id, not stored. Tried on the emulator (phone, tablet size, dark, large text); app and notebook on-device tests run. Not committed.

## 2026-12-28 - Redesign phase 5, the notebook page
The page is a sheet bound in its notebook's cover colour. Lined, grid and the new dotted ruling scroll with the writing, typed text sits on the lines, and page turning is below the sheet. A newer text field tried first lost letters typed quickly, so the page keeps the kind used before. Tried on the emulator (phone, tablet size, dark, large text, handwriting); app and notebook on-device tests run. Not committed.

## 2026-12-28 - Redesign phase 6, study time and goals
Database schema 22 adds study time by day and the chosen daily goal. Time counts while the reader, a notebook page or a test is in front, once however many are side by side. Home shows today against a goal, the last seven days and a few marks. The goal the app sets is the middle of the last seven studied days plus five minutes, between 10 and 60, and can be changed by hand. These limits are choices made here, not measured. History starts with this version. Not committed.

## 2026-12-28 - Redesign of the remaining screens
Tutor, Tests, Diagrams, Progress, Settings, AI models, memory and backup (D-127, `docs/REDESIGN_PLAN.md` section 6). Build, unit tests and code checks pass. Not run on a device or emulator, so none of these screens has been looked at. Not committed.

## 2026-12-28 - Remaining screens checked on the emulator
All on-device tests pass (154 run, 38 skipped for missing models or data). Looked at with a made-up file on phone and tablet size; dark with large text, and high contrast, on some screens. Fixed: the Tutor no longer shows buttons that cannot be used and "Speak" sits inside the question box; the Settings links no longer look disabled. Not seen: a model's answer, the panel for a picked diagram box, the comparison table, remembered items, restoring a backup, importing a model. Not committed.

## 2026-12-28 - Visual design system, all phases
The owner's specification (D-129, `docs/REDESIGN_PLAN.md` section 7). Build, unit tests and code checks pass; all on-device tests pass on the emulator (155 run, 38 skipped for missing models or data). Two tests were updated for the new Progress place. Looked at on phone and tablet size in light and dark, with large text and high contrast on some screens. Fixed after looking: second buttons that read as switched off. Seen: a made-up file through import, a test, its result and a mind map. Not seen: a model's answer, a real device. Not committed.

## 2026-12-28 - Home dashboard redesign
D-130. Build, unit tests and code checks pass. On the emulator all on-device tests passed (156 run, 0 failures, 38 skipped), and Home was looked at on phone and tablet sizes, light and dark, and with large text; Continue, a notebook and a revision topic opened the right places. That look led to three fixes: an edge around the page picture, a week chart scaled to the longest day, and one tile to a row with large text. After those, the build checks and the Home screen tests passed again. Not tried on a real device. Not committed.
