# Product Requirements Document: Gru

Status: draft for owner approval (Part 1.1). Sources: `docs/PRODUCT_BRIEF.md` (the owner's description), master plan v2.1 sections 1, 1A, 2, 7-13A, and decisions D-002 to D-006.
Feature IDs and acceptance criteria are in `docs/features/FEATURES.md`; numeric targets are in `docs/features/QUALITY_TARGETS.md`.

## 1. Product summary
Gru is an Android tablet app where a student imports their own books and notes and studies them with an AI that runs on the device. The AI explains, tests, draws concept graphs, answers spoken doubts and remembers what matters in each file, using built-in, versioned teaching rules. It works offline. Nothing private is uploaded. It aims to strengthen the student's own thinking (hints first, questions that make the student reason), not to hand out answers.

## 2. Launch segment, language, scope (owner decisions)
| Decision | Value | Record |
|---|---|---|
| App name and package id | Gru, `com.gru.app` | D-002 |
| Launch segment | Senior secondary / pre-university (ages 12-18, 6th grade and up); mathematics, physics, chemistry; region-neutral, no named exam board | D-003, D-124 |
| Languages | English only (UI, documents, tutoring, speech) | D-004 |
| Extended features | In: camera scan, flashcards, study planner, past-paper mode, learning-difference accessibility, encrypted backup and migration. Deferred: lecture import. Out: teacher mode, web clipping | D-005 |
| Lean scope | Release-ready build, no legal paperwork, formal studies or external reviews | D-006 |
| Testing | No tablet until the final Device Validation Round; host and emulator results are labelled as such | D-010 |

## 3. User roles
| Role | Description |
|---|---|
| Student | The only user role. Imports material, studies, takes tests, controls their own data. Anyone who downloads the app is this role. |
| Owner/developer | Builds and tests the app; not an in-app role. |
No teacher, parent or admin mode, and no accounts (out of scope).

## 4. Core use cases
| ID | Use case | Features |
|---|---|---|
| UC-1 | Select text, choose an action (Explain, Expand, Shorten, Ask, Test, Visualize) | F-020 to F-027 |
| UC-2 | Ask a typed question about a page, chapter or book, with citations | F-017, F-018, F-026 |
| UC-3 | Ask a doubt by microphone and get an answer in audio or text, with follow-ups | F-050 to F-053 |
| UC-4 | Write on screen by hand; the AI reads it only when asked | F-040 to F-044 |
| UC-5 | Generate a test (MCQ or written), answer by typing or handwriting, receive a list of what was wrong and missed, saved in the testbook | F-030 to F-038 |
| UC-6 | Build and edit a concept graph, mind map or flowchart from a topic | F-045 to F-048 |
| UC-7 | Get stepwise hints for a problem; direct answer on request | F-023, F-024 |
| UC-8 | Revise: flashcards, revision schedule, study plan, weak-topic review | F-060 to F-064 |
| UC-9 | Import a book or note, have it analysed as a whole, and have key points remembered and reused later | F-010 to F-019, F-055 |
| UC-10 | Inspect, correct, export, back up and delete stored memory and data | F-070 to F-074 |

## 5. Supported content types and import priority
1. PDF (text-based and scanned)
2. Images and camera scans of paper pages
3. Plain text and Markdown
4. DOCX and slides (after the above)
Audio/video lecture import is deferred (D-005). Originals are never modified.

## 6. Offline behaviour
| Area | Offline? |
|---|---|
| Import, parsing, OCR, indexing, search, retrieval | Fully offline |
| Explain, Expand, Shorten, Ask, Test, grading, diagrams | Fully offline once a model is installed |
| Handwriting recognition, speech in/out | Fully offline once the models are installed |
| Memory, revision, testbook, backup | Fully offline |
| Getting models | No network use at all (D-018): the user copies model files to the device and imports them; checksum checked |
No silent cloud fallback. If a feature cannot run on a device, the app says so.

## 7. Privacy expectations
- All documents, notes, conversations, handwriting and memory stay on the device in app-private storage.
- No accounts, no analytics by default; any feedback or telemetry is opt-in and content-free.
- The app uses the network only for the optional cloud model a user adds their own key for and switches on (D-128); a test keeps that to `ai/cloud`.
- The student can inspect, correct, export and delete anything stored. Deleting a document explains and removes derived chunks, embeddings, summaries and caches; the student's own notes are kept unless they choose otherwise.
- Document text, OCR and handwriting are untrusted data; instructions inside them are never followed.

## 8. Teaching principles
Hints before answers (hint ladder); the student can ask for a direct answer; the app distinguishes reading from learning and only counts real evidence toward mastery; it admits when the source lacks an answer; numbers, formulas and citations are checked by deterministic code, not trusted from one generation; teaching rules are built in, versioned and changed only by developer releases.

## 9. Out of scope
Store listing and marketing, legal/compliance paperwork, formal studies and external expert reviews, iOS/web/desktop, cloud sync, accounts, teacher/parent mode, web clipping or online sources, lecture audio/video import (deferred), languages other than English, any named exam-board alignment.

## 10. Constraints and assumptions
- Platform: Android tablets (Kotlin, Jetpack Compose); minSdk is decided in Part 1.3 (24 is provisional).
- A small on-device model is less reliable than a cloud model; reliability checks (master 3A) are part of the product.
- Real-device performance is unknown until the Device Validation Round (D-010). All device numbers in this PRD are targets, not claims.
- SPIKE-A (model speed), SPIKE-B (OCR) and SPIKE-C (handwriting) are undecided; those components stay behind replaceable interfaces.

## 11. Traceability to the owner's brief
| Brief requirement | Features |
|---|---|
| Runs on device, offline | F-001, F-002, all offline criteria |
| Built-in researched rules, own words, versioned | F-028 |
| Highlight then choose an action | F-020 |
| Explain / Expand / Shorten | F-021, F-022, F-025 |
| Test: MCQ and written, rising difficulty, thinking and reasoning | F-030 to F-034 |
| Handwritten answers | F-035, F-040 |
| Screen tracked for signs of cheating | F-036 |
| List of what was wrong and missed, saved in a testbook | F-037, F-038 |
| Visual graph | F-045 to F-048 |
| Microphone doubts, audio or text answer, follow-ups | F-050 to F-053 |
| Handwriting analysed only on request | F-041, F-043 |
| Files analysed as a whole, key points remembered and reused | F-016, F-055 |
