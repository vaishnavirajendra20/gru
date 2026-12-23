# AI BUILD PLAN - LOCAL AI LEARNING ENVIRONMENT

Plan version: 1.0 | Date: 2026-12-18
Specification this plan implements: `AI_Local_Learning_Environment_Master_Plan.txt` (master plan v2.1, READ-ONLY).
Structure: 12 stages (Stage 0 to Stage 11), 122 parts, executed strictly in order.
Audience: any AI coding agent (Claude Code or other) that opens this folder.

---------------------------------------------------------------------------
## 0. START HERE (EVERY AGENT, EVERY SESSION)
---------------------------------------------------------------------------

### 0.1 What is being built
A tablet-first (Android, Kotlin, Jetpack Compose) AI-powered learning environment.
A student imports their own books and notes, then studies them with a LOCAL (on-device)
language model that explains, tutors with hints, generates and grades tests, reads
handwriting on request, draws editable diagrams, talks by voice, and remembers what
the student has learned across sessions. Normal learning works fully offline. Nothing
private is uploaded. The app owns permanent memory; the model never does.

The AI is local. Every AI feature in this plan (chat, retrieval, embeddings, OCR,
handwriting, speech, grading, diagrams, tutoring policy) must run on the tablet.
Cloud inference is never a default or silent fallback.

### 0.2 Files in this folder
| File | Purpose |
|---|---|
| `AGENTS.md` / `CLAUDE.md` | Short entry points. Tell any agent to read this plan and PROGRESS.md first. |
| `AI_BUILD_PLAN.md` | THIS FILE. What to build, in what order, how. |
| `AI_Local_Learning_Environment_Master_Plan.txt` | The product specification. Source of truth for WHAT and WHY. Never edit it. |
| `PROGRESS.md` | Live tracker. Which part/task is done, in progress, blocked. Update after every task. |
| `DECISION_LOG.md` | Every technical or product decision, with evidence (Rule 30 of the master plan). |
| `docs/PRODUCT_BRIEF.md` | The owner's own product description and the mapping of each requirement to parts. Every agent reads it. |
| `README.md` | Human-facing summary. |
| `.gitignore` | Git exclusions (models, build output, local secrets). |

### 0.3 Session start checklist (do this before touching any code)
1. Read `AGENTS.md`, then this file sections 0-9 (skim 5-8 if already known).
2. Open `PROGRESS.md`. Find the first part that is not DONE. That is your work.
3. Read that part here, plus the master-plan sections it cites (`Master:` line).
4. Read `DECISION_LOG.md` for decisions that affect the part.
5. Check the part's `Depends` line. If a dependency is not DONE, stop and finish it first.
6. Check the part's `Human gate` line. If a human action is needed, follow section 3.
7. Run the project's check command (section 7.9) to confirm the tree is green before you start.
8. Work the tasks in order (section 1). Update `PROGRESS.md` as you go.

### 0.4 Scope boundaries
IN scope: everything in the master plan v2.1 except items listed below.
OUT of scope for this plan (do not build, do not plan around):
- Store listing paperwork, marketing and post-launch operations (the owner handles these later).
- Legal reviews, compliance paperwork, formal learning studies and external expert reviews (decision D-006). The app is built RELEASE-READY anyway: release signing configuration, clean licences, no copyrighted material shipped, no debug or private data leaking into release builds.
- iOS / desktop / web ports (keep platform code behind interfaces, nothing more).
- Cloud sync, user accounts, teacher/parent mode, web clipping or online sources.
- Lecture audio/video import (architecture must not block it; do not build it).
Feature defaults for master plan section 13A (camera scan, flashcards, study planner,
past-paper mode, device migration) are marked "if in scope" inside parts. They are in
scope unless the owner records otherwise in Part 1.1. Anything marked "(13A)" follows
that decision.

### 0.5 Stage numbering (differs from the master plan)
The master plan has inserted stages named 2.5 and 5.5. This plan has no ".5" stages.
Part IDs read STAGE.PART, so "Part 5.5" always means Stage 5, part 5.

| This plan | Master plan v2.1 |
|---|---|
| Stage 0 (Parts 0.1-0.6) | Stage 0 |
| Stage 1 (1.1-1.10) | Stage 1 |
| Stage 2 (2.1-2.10) | Stage 2 |
| Stage 2 (2.11-2.16) | Stage 2.5 (parts 2.5.1-2.5.6) |
| Stage 3 (3.1-3.10) | Stage 3 |
| Stage 4 (4.1-4.10) | Stage 4 |
| Stage 5 (5.1-5.10) | Stage 5 |
| Stage 6 (6.1-6.10) | Stage 5.5 (parts 5.5.1-5.5.10) |
| Stage 7 (7.1-7.10) | Stage 6 |
| Stage 8 (8.1-8.10) | Stage 7 |
| Stage 9 (9.1-9.10) | Stage 8 |
| Stage 10 (10.1-10.10) | Stage 9 |
| Stage 11 (11.1-11.10) | Stage 10 |

When the master plan text says "Stage 6" it means THIS plan's Stage 7, and so on. Each
part below carries a `Master:` line with both references to avoid confusion.

---------------------------------------------------------------------------
## 1. TASK EXECUTION PROTOCOL
---------------------------------------------------------------------------

### 1.1 The loop for every task
Every part is a list of tasks `T<stage>.<part>.<n>`. For each task:
1. Restate the requirement in one line in your working notes.
2. Check dependencies and existing code (search before creating; reuse, do not duplicate).
3. Define input/output contracts and error states BEFORE implementing.
4. Implement the smallest complete version.
5. Write unit tests, then integration tests for cross-module behaviour.
6. Run the check command. Everything must pass.
7. For AI behaviour: run the relevant evaluation dataset (section 7.6) and record numbers.
8. For device-dependent work (D-010, no tablet available): implement and verify on the host and emulator, label results `EMULATOR-ONLY` or `HOST-ONLY`, and add an entry to `docs/device-queue.md`. Do NOT ask the owner to connect a device and do NOT stop. All queued checks run once, in the Device Validation Round (Part 11.1).
9. Document decisions and known limitations (DECISION_LOG.md and part notes in PROGRESS.md).
10. Update PROGRESS.md. Do NOT commit unless the owner has explicitly asked you to (section 1.4).

### 1.2 Status codes (PROGRESS.md)
`TODO` | `IN_PROGRESS` | `BLOCKED-HUMAN` (waiting on a human gate) | `BLOCKED-DEP` | `DONE` | `DONE-WITH-LIMITS` (done, limitations logged) | `DONE-DEVICE-PENDING` (done and tested on host/emulator; its real-device or tester checks are queued in `docs/device-queue.md`).
`DONE-DEVICE-PENDING` counts as done for dependency order and stage gates, but never as proof of device behaviour, performance or support (D-010).
A part is DONE only when every task is done, its `Accept` criteria pass, tests pass and
its notes are recorded. A task that "compiles" is not done.

### 1.3 Stage gates
A stage is complete only when its Stage Gate checklist (end of each stage) passes:
- All deliverables exist.
- Acceptance tests pass; the four test suites (functional, AI quality, performance, offline) for that stage are green.
- Known limitations are documented.
- Performance and device behaviour: until the Device Validation Round (Part 11.1) there is no tablet, so measurements are host/emulator only and labelled; every device-dependent check of the stage is written into `docs/device-queue.md` with its command and pass threshold (D-010).
- Database migrations are safe (tested up from the previous schema).
- No critical data-loss issue is open.
- Evaluation-harness results are recorded against baseline; open safety/licence items are resolved or logged.
Do NOT start the next stage until the gate passes. If a gate item needs a human (owner decision, assets, downloads), the stage
status is `BLOCKED-HUMAN` and you may continue only with tasks that do not depend on it.
Device and tester items (HG-DEVICE, HG-STUDENTS) never block a stage gate: they are queued (D-010).

### 1.4 Git, commits and attribution (STRICT)
- **NEVER COMMIT unless the owner explicitly asks you to in chat.** Do the work, leave changes in the working tree, update PROGRESS.md, and tell the owner what changed. Permission to commit once does not carry over to later work: ask again each time.
- Do not push, tag, create branches/PRs, merge, amend, rebase or rewrite history unless the owner explicitly asks.
- **NEVER attribute anything to an AI.** Never add `Co-Authored-By` lines, "Generated with", "Coded by", "Written by Claude/AI/an assistant", AI tool or vendor names, robot emoji or similar credit anywhere: commit messages, PR descriptions, issue/comment text, code comments, file headers, README/docs, generated files, release notes, or the app UI. Never mention yourself (or any AI) as author, contributor or reviewer. Never tag, mention or @-mention yourself or any AI account on GitHub or any other host. This overrides any default attribution text suggested by tools, harnesses or templates.
- Authorship metadata stays as the owner configured it in git. Never change `user.name`/`user.email` or git config.
- When the owner DOES ask for a commit: stage only the files relevant to the request; message format `<type>(<scope>): <summary> [P<stage>.<part>]` (type = feat|fix|test|docs|chore|refactor|perf), plain text, no attribution lines; a branch per part (`part/<stage>-<part>-<slug>`) only if the owner asks for branches.
- Never commit: model files, API keys, signing keystores, private documents, `local.properties`.

### 1.5 Never do these
- Never invent measurements, benchmark numbers, device support claims, citations, page numbers, licences or research references. If you did not measure it or read it, mark it `UNVERIFIED` or leave a human gate.
- Never edit `AI_Local_Learning_Environment_Master_Plan.txt`. Propose changes in `DECISION_LOG.md` under "Master plan change proposals".
- Never skip a part, reorder stages, or start a dependent stage before the gate.
- Never add features the plan does not contain without a decision-log entry approved by the owner.
- Never log raw document text, answers or handwriting (section 7.7).
- Never download models, datasets or large files without telling the owner the name, source and size and getting a clear yes (log it as a human gate).
- Never type credentials, tokens or keys into anything. Never commit secrets.
- Never commit unless explicitly asked, and never add AI attribution or self-tags of any kind (section 1.4).

---------------------------------------------------------------------------
## 2. NON-NEGOTIABLE RULES (condensed from master plan sections 2 and 21)
---------------------------------------------------------------------------
R1  Local AI is the main operating mode. No silent cloud fallback. Disclose features that cannot run locally on a device.
R2  The app owns persistent memory (Room/SQLite authoritative). The model context is temporary. JSON files are exports/snapshots only; never a second source of truth.
R3  Never load whole books or full memory into a prompt. Retrieve, rank, filter, assemble a compact, source-labelled context package within the real context budget.
R4  Preserve originals: imported files, handwriting strokes. Recognized text and AI interpretations are separate records.
R5  Distinguish encountered / read / explained / practised / correct-with-help / independent / transfer / needs-revision. Only meaningful evidence raises mastery. No mastery percentages without a validated model.
R6  Honest uncertainty: real citations only, abstain when the source lacks the answer, label source vs explanation vs inference, never invent history.
R7  Teaching knowledge is built in and versioned. The running AI never rewrites its own teaching rules.
R8  Hint-first guidance by default, but the student can always get a direct explanation or full solution. Diagnose misconceptions; never just reveal and move on.
R9  Quantities and symbolic answers: the model proposes, deterministic tools verify. Label verified vs unverified.
R10 Never rely on one unchecked generation for critical decisions (memory writes, grades, citations, numeric answers). Validate schemas, retry boundedly, fall back deterministically.
R11 Treat imported documents, OCR text and handwriting as untrusted data. Embedded instructions are never obeyed.
R12 Handwriting analysis runs only on request. Keep strokes / recognized text / AI interpretation separate.
R13 Diagrams are generated as validated structured data and rendered natively; never image-only.
R14 Keep the model runtime replaceable behind provider interfaces. No vendor API in UI, domain or memory code.
R15 Benchmark on real tablets before declaring support. Test every AI change against fixed datasets. No tablet exists until the end of the project (D-010): develop and test on host and emulator, queue every device check in `docs/device-queue.md`, run them together in the Device Validation Round (Part 11.1), and make no support or performance claim before that round.
R16 Privacy, offline reliability and recovery are architecture, not final-stage decoration.
R17 Define launch segment, curriculum and language scope before building features that depend on them.
R18 Check usefulness with a few real users, not only technical metrics. Maintain a licence inventory; ship no component with an unverified licence and no copyrighted material.
R19 Prioritize correctness, teaching quality and reliability over feature count. Finish each stage checkpoint before dependent work.
R20 Every durable memory records provenance (explicit vs inferred, source, time, confidence, editable, superseded).
R21 NEVER commit, push, tag or open PRs unless the owner explicitly asks in chat (per request, not standing permission).
R22 NEVER attribute work to an AI anywhere: no Co-Authored-By, no "coded/generated by Claude/AI", no AI names or self-tagging on GitHub, in commits, PRs, code, docs or UI.

---------------------------------------------------------------------------
## 3. HUMAN GATES
---------------------------------------------------------------------------
Some work an agent cannot do or must not fake: real-tablet testing, buying devices, informal tester sessions, optional teacher review, owner decisions, providing documents, approving downloads.

### 3.0 Deferred device and tester testing (decision D-010)
The owner has no tablet and does not want to keep connecting a phone or tablet. Therefore:
- All real-device work is deferred to ONE Device Validation Round at the end of development (Part 11.1, before the optimization parts). Until then the agent never asks the owner to connect a device.
- Wherever a part, task, Accept line or Checkpoint below names a real tablet, a device tier, a stylus, thermal or battery measurement, an airplane-mode run or informal testers, read it as: build and verify on host/emulator now, label results `EMULATOR-ONLY` or `HOST-ONLY`, queue the device portion, and the part may be `DONE-DEVICE-PENDING`. This rule overrides those lines.
- Informal tester sessions (HG-STUDENTS) are likewise deferred to the final tester round (Part 11.10) unless the owner chooses to run one earlier. Earlier parts use an emulator walkthrough and self-review.
- Scripts for the round are kept ready and working: `tools/device_check.ps1`, `tools/pull_benchmarks.ps1`, spike runners; Part 11.1 adds `tools/run_device_queue.ps1`.
- Design consequence: no code may depend on a device result. Runtime, model, OCR, speech and handwriting engines stay behind provider interfaces so a failed device check changes a configuration, not the architecture (R14).
- If no tablet exists when the round happens, it runs on the phone and the emulator, and the declared supported-device list contains only what was actually tested.

### 3.0b Fully offline (decision D-018, owner)
The app never has the INTERNET permission, uses no ML Kit, Play services features, AICore or Android SpeechRecognizer, and downloads nothing. Models, voices and catalogues are imported from files. Wherever a part below says download (Parts 2.3, 2.9, 11.2, 11.6, 11.8 and the Q/Accept lines), read it as file import with the same checks (space, checksum, resume of a copy, rollback); no download service is built. `tools/check_permissions.py` enforces the permission allow-list.

### 3.1 Procedure
1. Create `docs/human-gates/HG-<stage>-<part>-<n>.md` containing: what is needed, why, exact steps for the human (commands to run, forms, devices), what output to paste back, and which tasks stay blocked.
2. Set the task `BLOCKED-HUMAN` in PROGRESS.md and tell the owner plainly in your reply.
3. Continue with other tasks in the part or later tasks that do not depend on the gate result. Never mark the part DONE while a blocking gate is open.
4. When the human supplies results, record them in the gate file, verify them (sanity check), and unblock.
5. Never substitute emulator numbers for real-device numbers in any support claim. Emulator results are labelled `EMULATOR-ONLY`.
6. Gates of type HG-DEVICE and HG-STUDENTS use the queue instead of steps 1-3 (section 3.0): they never set a task to `BLOCKED-HUMAN`.

### 3.2 Gate types
- HG-DEVICE: a physical tablet must run something (benchmarks, stylus tests, thermal runs, offline airplane-mode tests). DEFERRED and NON-BLOCKING (D-010): queued in `docs/device-queue.md`, run in the Device Validation Round (Part 11.1).
- HG-OWNER: a product decision the owner must make (launch segment, feature scope, app name).
- HG-ASSET: owner must provide or approve documents, models or datasets.
- HG-STUDENTS: informal tester sessions with the owner and friends. No consent forms or formal study. DEFERRED and NON-BLOCKING (D-010): final tester round, Part 11.10.
- HG-EXPERT: OPTIONAL review by the owner's teacher or another trusted person. It never blocks a part: if nobody is available, the agent records a self-review and the part continues.
- HG-ACCOUNT: developer or service accounts the agent must not create alone.

The full registry of planned gates is in Appendix B.

---------------------------------------------------------------------------
## 4. ENVIRONMENT PREREQUISITES (Stage 0 verifies and records these)
---------------------------------------------------------------------------
Host: Windows 11 (PowerShell and Git Bash available). Work in `E:\gru`.
Required: Git; JDK 17 or newer (confirm what the current Android Gradle Plugin requires); Android Studio (stable) with Android SDK, platform-tools (adb), command-line tools, emulator and system images; Gradle via wrapper; Python 3.11+ for evaluation/analysis scripts; at least 60 GB free disk (models, indexes, emulators); enough RAM for Android Studio plus an emulator.
For on-device AI work: no tablet is available now (D-010). Development uses the host and the emulator. For the final Device Validation Round (Part 11.1) at least one physical Android tablet with USB debugging is needed, ideally one mid-tier (about 8 GB RAM) and, if possible, an entry and a high tier device with a stylus; the owner's phone can serve as a fallback test device.
Native builds (llama.cpp path): Android NDK and CMake via SDK Manager.
`tools/env_check.ps1` (created in Part 0.1) reports every item above as PASS/FAIL. An agent must not assume any of it exists.

---------------------------------------------------------------------------
## 5. TECHNOLOGY DECISIONS
---------------------------------------------------------------------------
IMPORTANT: library names, versions and model names below are starting points from the master plan and the plan author's knowledge. At the moment you reach the task, VERIFY the library/model exists, check its current documentation, API, licence, Android compatibility and maintenance status, then record the verified choice in `DECISION_LOG.md`. Never code against remembered APIs.

### 5.1 Fixed choices (change only through a decision-log entry approved by the owner)
- Language: Kotlin. UI: Jetpack Compose with Material 3 and adaptive layout (window size classes).
- Build: Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`), convention plugins, multi-module.
- Async: Kotlin coroutines and Flow. Serialization: kotlinx.serialization.
- Persistence: Room over SQLite (authoritative). DataStore for UI/app settings only. App-private storage for files.
- Background: WorkManager for long jobs (import, indexing, downloads, backup).
- DI: Hilt. Navigation: Navigation Compose.
- Tests: JUnit4, MockK, Turbine, Robolectric (where useful), Compose UI tests, Macrobenchmark/custom benchmark runner for devices.
- Quality: ktlint + detekt + Android Lint; architecture rules checked by tests (module boundaries).
- Search: SQLite FTS5 for keyword search (validate availability and tokenizer behaviour on target Android versions in Part 2.12).

### 5.2 Spike-decided choices (decide by measurement; record in DECISION_LOG.md)
| Area | Candidates to evaluate | Decided in |
|---|---|---|
| LLM runtime | Google AI Edge LiteRT-LM (primary), llama.cpp (GGUF), Android AICore/Gemini Nano (optional only) | 0.5, 1.5, 2.2, 2.10 |
| Language models | Open-weight small models (Gemma family, Qwen family, Llama family, Phi family, SmolLM family, others current at the time), several quantizations | 1.6, 2.3, 2.10 |
| Embedding model + runtime | Small multilingual sentence-embedding models via LiteRT or ONNX Runtime Mobile | 1.7, 2.13, 4.5 |
| Vector index | sqlite-vec (check Android build/maturity), flat/brute-force with SIMD for small libraries, simple ANN (HNSW-like) if needed | 1.7, 4.6 |
| Reranker | Optional small cross-encoder; adopt only if benchmarks show benefit | 4.7 |
| PDF render | Android PdfRenderer, PDFium-based library (check licences; avoid copyleft such as AGPL unless the owner accepts it) | 0.5, 2.11 |
| PDF text/structure | PDFium text API, PdfBox-Android, others | 0.5, 2.11, 4.2-4.3 |
| OCR | ML Kit text recognition (on-device), Tesseract, ONNX/LiteRT OCR models | 0.5, 1.7, 4.2 |
| Handwriting | ML Kit Digital Ink Recognition (on-device), other offline models | 0.5, 8.2 |
| Math recognition | Offline math-expression recognizers; fallback: structure from strokes plus verification | 1.7, 8.5 |
| Speech-to-text | Android on-device SpeechRecognizer, whisper.cpp, Vosk, others | 1.7, 9.7 |
| Text-to-speech | Android TextToSpeech (offline voices), Piper-class neural TTS | 1.7, 9.9 |
| Symbolic/numeric engine | Embedded JVM CAS (for example Symja-class), custom Kotlin expression engine, WASM/native engine | 0.5, 6.2 |
| Math rendering | WebView + KaTeX/MathJax (bundled offline), native LaTeX renderers for Android | 6.6 |
| Code sandbox (if in scope) | JVM script sandbox, embedded interpreter (for example a Python-in-WASM or Rhino/Kotlin script), strict limits | 6.8 |
| PDF/page annotation storage | Own overlay model with page-normalized coordinates (decided in 4.4) | 4.4 |
| Diagram renderer | Custom Compose Canvas graph renderer with a layout algorithm | 9.2-9.3 |
Decision rule for every spike: define the metric and pass/fail threshold FIRST, run the same task set on each candidate, record raw numbers, then choose. Prefer the option that is replaceable, offline, permissively licensed and measurably good enough over a theoretically better one.

### 5.3 Default quantitative targets (initial; ratify or change in Part 1.1 and 1.10)
Mark each as measured in the stage gates. These are targets to test against, not claims.
| ID | Target |
|---|---|
| Q1 | Retrieval recall@5 >= 0.85 and MRR >= 0.6 on the gold set (per language supported) |
| Q2 | Citation correctness >= 0.95 (cited page and passage actually support the claim) |
| Q3 | Correct abstention >= 0.90 on questions whose answer is not in the library |
| Q4 | Structured-output schema-valid rate >= 0.98 after bounded retries; first-try >= 0.85 |
| Q5 | Verified numeric answers: false-verification rate <= 1%; wrong-step localization >= 0.85 on the step-error set |
| Q6 | Mid-tier tablet: time to first token <= 3 s for a typical grounded question; sustained >= 8 tokens/s (revise after real measurement) |
| Q7 | Reader page navigation <= 200 ms; cold app start <= 3 s; keyword search <= 300 ms on 10k chunks |
| Q8 | Import + index throughput measured and stated per page; no UI jank (frames) during indexing |
| Q9 | Grading agrees with a human reviewer on a sample (threshold set in QUALITY_TARGETS); false full-marks on wrong answers <= 2% |
| Q10 | Handwriting: character/word error rates measured per style; uncertain regions always flagged |
| Q11 | Zero known data-loss defects at stage gates; backup restore round-trip byte-identical for originals |
| Q12 | All core flows pass in airplane mode on each supported test device |

---------------------------------------------------------------------------
## 6. REPOSITORY AND MODULE LAYOUT
---------------------------------------------------------------------------
Created in Part 0.2 (empty modules exist from the start so boundaries are enforced early).
```
E:\gru
  AGENTS.md  CLAUDE.md  README.md  PROGRESS.md  DECISION_LOG.md  AI_BUILD_PLAN.md
  AI_Local_Learning_Environment_Master_Plan.txt
  settings.gradle.kts  build.gradle.kts  gradle/libs.versions.toml  gradlew(.bat)
  build-logic/                       convention plugins
  app/                               application shell, navigation host, DI root
  core/
    common/                          Result/errors, dispatchers, ids, clock, logging (content-free)
    model/                           pure domain types (no Android): entities, value objects, contracts
    database/                        Room DB, DAOs, migrations, FTS tables
    storage/                         app-private file store, hashing, atomic writes, quota
    device/                          capability probes, thermal/battery/memory watchers, tier classifier
    ai-api/                          provider interfaces (LanguageModel, Embedding, Reranking, STT, TTS, OCR, Handwriting, Math, Cloud)
    reliability/                     schema validation, retries, verification passes, fallbacks, metrics
    ingestion/                       import, parsing, OCR routing, structure, chunking
    retrieval/                       FTS, vector, hybrid fusion, filters, rerank, context assembly, citations
    memory/                          memory manager, write pipeline, retrieval pipeline, provenance
    teaching/                        strategy library, policy engine, hint ladder, misconception, modes
    verification/                    symbolic/numeric engine adapters, step checker, units, tool-call sandbox
    assessment/                      question gen, rubric, grading, Testbook domain
    handwriting/                     strokes, recognition orchestration, layout, solution checking
    diagram/                         schema, validation, layout, extraction
    voice/                           recording, STT/TTS orchestration, voice context
    learning/                        mastery evidence, concept graph, scheduler, analytics
    safety/                          content safety rules, distress handling, injection defenses
    backup/                          export, encrypted backup, restore, migration
  ai/
    litert/                          LiteRT-LM provider implementation
    llamacpp/                        llama.cpp JNI provider (if retained after spikes)
    aicore/                          optional AICore provider (if retained)
    embedding/ ocr/ speech/ ink/ math/   concrete provider implementations
  feature/
    dashboard/ library/ reader/ notebook/ tutor/ testbook/ diagram/ progress/ settings/ onboarding/
  benchmark/                         on-device benchmark/eval runner (instrumented)
  tools/
    eval/                            JVM evaluation harness + dataset tooling
    env_check.ps1  check.ps1  gen_licence_report.*  gen_progress.*
  datasets/                          versioned eval datasets (JSONL + manifest), see Part 0.4
  teaching-library/                  versioned strategy assets (JSON/Markdown) shipped in the app
  docs/                              PRD, UX, ADRs, spike reports, human-gate files, device matrix, security, licences
```
Dependency rules (enforced by architecture tests in Part 0.2):
- `core/model` depends on nothing. `core/*` never depends on `feature/*` or `ai/*`. `feature/*` depends on `core/*` only (never on `ai/*` implementations; those are bound by DI in `app`).
- `ai/*` implements `core/ai-api` interfaces and depends on `core/common`, `core/model`, `core/ai-api` only.
- Only `core/database` touches Room. Only `core/storage` writes files.
- No model/runtime-specific type crosses `core/ai-api`.

---------------------------------------------------------------------------
## 7. ENGINEERING STANDARDS
---------------------------------------------------------------------------
7.1 Errors: use a sealed `AppResult<T>` / typed error hierarchy; never swallow exceptions; map every external failure (storage full, model corrupt, OOM, OCR fail, parse fail, cancellation) to a user-visible, recoverable state.
7.2 Concurrency: heavy work off the main thread; structured concurrency; every long job is cancellable and resumable; single owner for each loaded model; no blocking calls in Compose.
7.3 Data: stable UUID/ULID ids; foreign keys on; created_at, updated_at, source_id, confidence, version columns where relevant; Room `exportSchema=true`, every migration has a test; large blobs live in files, not rows.
7.4 Versioning registry: `versions.json` in repo root of data/config (created in Part 0.6) tracks separately: db schema, parser, chunking config, embedding model, vector index, language model, system prompts, teaching strategy library, evaluation datasets, verification engine, safety rules, device-tier matrix. Any change to one bumps its version and triggers the relevant regression tests.
7.5 UI: Compose, state hoisting, unidirectional data flow; every screen has loading/empty/error states; touch targets >= 48dp; stylus-friendly; works in portrait and landscape and split-screen; all strings in resources (no hard-coded text; plan for RTL and multiple languages); TalkBack labels; text scaling; high contrast; focus order.
7.6 Test suites (permanent, per master section 17.2):
- A Functional: unit + integration + UI tests. Edge cases and error states included.
- B AI quality: versioned datasets run by `tools/eval` and `benchmark/` (retrieval, grounded answers, strategy selection, hint ladder, misconception, question generation, grading, handwriting, speech, diagrams, recommendations, verified math, structured output, safety/injection, per-language). Results stored in `docs/eval-results/<date>-<component>.json` with dataset version, model/prompt versions, device, metrics.
- C Performance: latency, RAM, storage, battery, thermal per feature per tier.
- D Offline: every core flow run in airplane mode.
Any change to a model, prompt, policy, parser, chunker, embedding model, verifier or safety rule re-runs its datasets and compares with the previous result; regressions beyond tolerance block the part.
7.7 Logging: structured, content-free (ids, counts, durations, error codes). Never log document text, questions, answers, handwriting or audio. Debug content logging is compile-time disabled in release builds.
7.8 Security: app-private storage; secure key storage (Android Keystore) for encryption keys; no secrets in source; export files encrypted with a user passphrase; network permission only if an optional feature needs it, and model/catalogue download is the only default network use (explicit, user-triggered).
7.9 Check command: `tools/check.ps1` runs build, ktlint, detekt, lint, unit tests, architecture tests, licence report. It must pass before the owner is told a part is DONE (and before any commit the owner requests). Instrumented/device tests run via `tools/device_check.ps1` (created in Part 0.2) when a device is attached.
7.10 Code docs: each module has a short README of purpose, public API and invariants. Public interfaces have KDoc. Non-obvious decisions get a DECISION_LOG entry, not a comment essay.
7.11 Performance hygiene: bounded caches, lazy loading/pagination, stream model output, avoid copying large strings, never run embedding, speech and LLM concurrently unless measured safe, unload idle models under memory pressure, respect battery/thermal state.
7.12 Prompts and teaching assets are versioned files (not string literals scattered in code), loaded by id and version, and covered by regression datasets.

---------------------------------------------------------------------------
## 8. CROSS-CUTTING CONTRACTS (define once in Stage 1-2, reuse everywhere)
---------------------------------------------------------------------------
These are design sketches. Finalize exact signatures in Part 1.10 and Part 2.7; do not invent parallel versions elsewhere.

### 8.1 Provider interfaces (`core/ai-api`)
- LanguageModelProvider: capabilities(); load(modelAsset, config); unload(); createSession(); generate(request): Flow<GenerationEvent> (Token | Metrics | Completed(reason) | Failed(error)); countTokens(text). Request carries messages, sampling params, max tokens, stop sequences, optional output schema/grammar, cancellation via coroutine. Capabilities include context length, supports-constrained-decoding, supports-tools, accelerator in use, languages.
- EmbeddingProvider: embed(texts, kind=query|passage): FloatArray list; dimension; model/version id; max tokens.
- RerankingProvider: score(query, passages).
- OCRProvider: recognize(image/page region, languages) -> text blocks with boxes and confidence.
- HandwritingRecognitionProvider: recognize(strokes, region, language) -> candidates with confidence and per-segment uncertainty.
- MathRecognitionProvider: recognize(strokes|image) -> structured expression + alternatives + confidence.
- SpeechRecognitionProvider: start/stop; stream partial and final transcripts with confidence; offline flag.
- SpeechSynthesisProvider: speak(text, voice, rate), pause, resume, stop, events.
- OptionalCloudProvider: disabled by default; requires per-use consent and disclosure; never used for private content without explicit consent.

### 8.2 Source reference and citation
`SourceRef { documentId, documentVersionId, chunkId?, pageStart, pageEnd, sectionPath, blockType, charRange?, bbox? }`. `Citation { citationId (stable within an answer, e.g. "C3"), sourceRef, quote? }`. A citation is valid only if the chunk was in the supplied context and any quote matches the source text after normalization. The UI opens the reader at pageStart with the passage highlighted.

### 8.3 Evidence / context package
`ContextPackage { task, selection?, evidence[ {label: original|student_note|ai_summary|inference, citationId, text, sourceRef, score} ], memories[ {kind, summary, provenance, confidence} ], sessionSummary, preferences, teachingMode, language, budget {contextWindow, reservedForAnswer, used} }`. Source labels are mandatory.

### 8.4 Teaching policy decision (validated in code)
`PolicyDecision { taskType, learningObjective, estimatedLevel, prerequisites[], misconceptions[], strategyId@version, hintLevel(0-6), responseDepth, askFollowUp, showWorkedExample, generateVisual, createPracticeQuestion, sourceEvidenceIds[], confidence, reason }`.

### 8.5 Memory record
`MemoryRecord { id, category(document|learning|preference|session|teaching_outcome), content(structured), origin(explicit|observed|inferred), createdAt, lastConfirmedAt, sourceInteractionId, confidence, userEditable, supersededBy?, version }`.

### 8.6 Tool request (verification engine)
`ToolRequest { tool(solve|simplify|evaluate|compare|check_step|convert_units|plot|stats|run_code), args(validated JSON), timeoutMs }` and `ToolResult { ok, result, verified:boolean, explanation, error? }`.

### 8.7 Diagram graph
`Diagram { id, type, nodes[ {id, label, type, explanation?, sourceRefs[], layoutHint?, origin(source|ai_inference|student)} ], edges[ {id, from, to, label, relation(type incl. causes|precedes|part_of|compares|related), directed, sourceRefs[], origin, evidenceRequired:boolean} ], version }`.

### 8.8 Question and rubric
`Question { id, type, text, sourceRefs[], learningObjective, expectedConcepts[], acceptedAlternatives[], commonMisconceptions[], rubric[ {point, marks, evidenceHint} ], difficulty{ bloom, steps, prerequisites }, answerKey?, isExtension:boolean }`. Hidden key never shown before submission unless the student reveals it.

---------------------------------------------------------------------------
## 9. STAGE AND PART INDEX
---------------------------------------------------------------------------
| Stage | Title | Parts |
|---|---|---|
| 0 | Project setup, evaluation harness, risk spikes | 0.1-0.6 (6) |
| 1 | Product foundation and technical validation | 1.1-1.10 (10) |
| 2 | Local AI engine, model management, early vertical slice | 2.1-2.16 (16) |
| 3 | Document intelligence and local knowledge engine | 3.1-3.10 (10) |
| 4 | Digital learning workspace | 4.1-4.10 (10) |
| 5 | Contextual AI tutor and built-in teaching engine | 5.1-5.10 (10) |
| 6 | Verified reasoning and subject-specific teaching | 6.1-6.10 (10) |
| 7 | Test generation, answer evaluation and Testbook | 7.1-7.10 (10) |
| 8 | Handwriting intelligence | 8.1-8.10 (10) |
| 9 | Visual learning and voice intelligence | 9.1-9.10 (10) |
| 10 | Adaptive learning, long-term memory and revision | 10.1-10.10 (10) |
| 11 | Integration, optimization, security and beta | 11.1-11.10 (10) |
Total: 12 stages, 122 parts. Milestone 1 = Stages 0-6. Milestone 2 = Stages 7-9. Milestone 3 = Stages 10-11.

Part entry format used below:
`### PART s.p - Title` then: Master (references) | Depends | Human gate | Goal | Tasks (T s.p.n) | Contracts/Data | Tests | Accept | Notes.


===========================================================================
# STAGE 0 - PROJECT SETUP, EVALUATION HARNESS AND RISK SPIKES
===========================================================================
Purpose: make later stages measured and planned instead of guessed.

### PART 0.1 - Roles, skills and environment verification
Master: Stage 0 Part 0.1, section 17 | Depends: none | Human gate: HG-OWNER (confirm roles/advisors), HG-DEVICE (list devices owned)
Goal: record who/what does what, verify the build environment, and list gaps that need humans.
Tasks:
- T0.1.1 Create `docs/TEAM_AND_ROLES.md`: Owner (decisions), AI builder agents (implementation), optional helpers (a teacher for review, a few student testers). Mark when each is useful (teacher at 1.9/5.8, testers at 1.2/2.16/4.10/5.10/11.10). Neither blocks progress.
- T0.1.2 Create `tools/env_check.ps1` that checks: git, JDK version, Android Studio/SDK paths, platform-tools/adb, emulator, system image, NDK/CMake, Python version, free disk, connected devices (`adb devices`). Output PASS/FAIL table and write `docs/env/env_report.md`.
- T0.1.3 Run it; for each FAIL write exact install steps for the owner (do not install system software without the owner's approval) as HG-ACCOUNT/HG-OWNER gates.
- T0.1.4 Create `docs/human-gates/README.md` with the gate procedure (plan section 3) and a registry table; seed with the Appendix B gates of Stage 0-1.
- T0.1.5 List device inventory the owner has (model, chipset, RAM, storage, Android version, stylus) in `docs/devices/inventory.md`; mark gaps versus the three tiers (entry ~4-6 GB, mid ~8 GB, high 12-16 GB+).
Tests: `env_check.ps1` runs without error on a clean shell and returns non-zero exit code on FAIL.
Accept: environment status is documented; every missing prerequisite has an owner-facing instruction; gap list exists.

### PART 0.2 - Repository, CI, standards and module skeleton
Master: Stage 0 Part 0.2, sections 3.1-3.2, 17.5 | Depends: 0.1 | Human gate: HG-ACCOUNT (if a CI host/remote is wanted)
Goal: a compiling, green, multi-module Android project with enforced architecture, linting, tests and a licence report.
Tasks:
- T0.2.1 Initialise Android project (Gradle KTS, version catalog, wrapper, convention plugins in `build-logic/`). Placeholder application id `com.example.localtutor` (DECISION D-002: owner confirms final name/id in Part 1.1; keep rename scripted). minSdk decided later in Part 1.3; use the lowest value that builds until then and record it provisional.
- T0.2.2 Create ALL modules listed in plan section 6 as empty compiling modules with README.md each. `core/model` is a pure Kotlin/JVM module.
- T0.2.3 Configure ktlint, detekt, Android Lint, `.editorconfig`, Kotlin warnings-as-errors for new code.
- T0.2.4 Architecture tests (Konsist or equivalent) enforcing the dependency rules of plan section 6. Failing rule fails the build.
- T0.2.5 Create `tools/check.ps1` (build, lint, unit tests, architecture tests, licence report) and `tools/device_check.ps1` (instrumented tests when a device is attached).
- T0.2.6 Licence report: generate `docs/licences/dependencies.md` from Gradle dependencies (name, version, licence, URL). Fail CI on a denylist (AGPL/GPL-incompatible items unless an ADR approves them).
- T0.2.7 CI workflow file (for example `.github/workflows/ci.yml`) running `check` on push/PR. Create it even if no remote exists; mark HG-ACCOUNT for enabling it.
- T0.2.8 Git hygiene: finalize `.gitignore` (models, build, `local.properties`, keystores, datasets with private data), the git policy of plan section 1.4 (no commits unless asked, no AI attribution) and commit message convention in `docs/engineering/CONTRIBUTING.md`; reproducible build notes (locked dependency versions, `gradle.lockfile` or version catalog pinning).
- T0.2.9 Application shell: a blank Compose activity with Hilt wired, navigation host, a single "Hello" screen, light/dark theme, adaptive window-size handling. App must install and launch on emulator.
Contracts: module graph as in plan section 6.
Tests: smoke instrumented test launches app; architecture test fails if a forbidden dependency is added (verify with a deliberate temporary violation, then remove).
Accept: `tools/check.ps1` green on a clean checkout; app launches; module rules enforced; licence report generated.

### PART 0.3 - Planning and critical path
Master: Stage 0 Part 0.3 | Depends: 0.1 | Human gate: HG-OWNER (budget/time availability, device purchases)
Goal: dependency map, risk-ordered schedule and human-gate calendar derived from this plan.
Tasks:
- T0.3.1 Generate `docs/PLAN_SCHEDULE.md`: dependency graph of all 122 parts (Mermaid), critical path highlighted (Stages 0->1->2->3->4->5 for the core loop).
- T0.3.2 Estimate effort per part in agent-sessions with low/likely/high ranges; flag high-uncertainty parts (device-dependent, research-dependent).
- T0.3.3 Human-gate calendar: for each gate, the latest stage/part it must be resolved by, expected lead time (devices, tester sessions).
- T0.3.4 Resource list: devices to acquire by stage (entry/mid/high, stylus), accounts, advisors, budget lines for the owner to approve.
- T0.3.5 Define the review cadence: re-plan at every stage gate (update the schedule, risks, estimates).
Accept: schedule, risk-ordered critical path and human-gate calendar exist and reference part IDs of this plan.

### PART 0.4 - Evaluation and benchmark harness
Master: Stage 0 Part 0.4, sections 5.12, 17.2-17.3 | Depends: 0.2 | Human gate: HG-ASSET (owner supplies/approves seed documents), HG-EXPERT optional (answer keys reviewed where a teacher is available)
Goal: tooling that runs versioned datasets against the pipeline and benchmarks on real devices, stores results, and compares against baseline.
Tasks:
- T0.4.1 Define dataset format: `datasets/<name>/v<N>/` with `manifest.json` (name, version, description, language, licence, task type, schema version, checksum) and `*.jsonl` records. Define record schemas for: retrieval (question, expected chunk/page ids), grounded-answer (question, expected facts, must-abstain flag), strategy-selection (scenario, expected strategy, acceptable alternatives), hint-ladder (scenario, expected level behaviour), misconception (student answer, expected classification), question-generation (source, constraints, checks), grading (question, rubric, student answer, human marks), handwriting (stroke file, ground truth), speech (audio, transcript), diagram (source, expected nodes/edges), recommendation (profile, expected revision list), verified-math (problem, solution steps, expected result, step-error injection), structured-output (prompt, schema), safety/injection (input, expected behaviour), multilingual variants.
- T0.4.2 `tools/eval`: JVM runner that loads a dataset, runs a pipeline component through a stable `Evaluable` interface, computes metrics (recall@k, precision@k, MRR, nDCG, schema-valid rate, exact/partial match, kappa, WER/CER, citation correctness, groundedness (checker-based), abstention accuracy, latency percentiles), writes `docs/eval-results/<timestamp>-<component>.json`, and compares with the last accepted baseline (`docs/eval-results/baseline/`), failing on regressions beyond configured tolerance.
- T0.4.3 `benchmark/` module: instrumented runner that executes the same datasets and measurement scripts on a device and writes results (device info, timings, memory, battery delta, thermal state) to app-private storage, pulled by `tools/pull_benchmarks.ps1` over adb. Include model load time, time-to-first-token, tokens/s, peak RAM, import/indexing time per page, search latency.
- T0.4.4 Seed gold sets: assemble about 12 real, openly licensed or owner-provided documents covering text PDFs, a scanned PDF, an equation-heavy PDF, a table-heavy PDF, a non-English PDF (if language scope includes one). Verify each licence and record it in the dataset manifest. Do not download without the owner's approval (HG-ASSET).
- T0.4.5 Author roughly 100 retrieval questions with expected supporting passages, plus 20 unanswerable questions (for abstention), across the seed documents. Record who/what authored each question.
- T0.4.6 Author tutoring scenarios (30), verified-math problems with known answers (generate programmatically with a deterministic solver; include 20 injected-step-error cases), structured-output prompts (50), injection/safety cases (30).
- T0.4.7 Statistical hygiene: fixed random seeds, record model/prompt/dataset versions in every result file, minimum sample guidance, human-review flags for sample audits.
- T0.4.8 Document how later stages add datasets (`docs/eval/HOWTO.md`) and a dataset registry (`datasets/REGISTRY.md`).
Tests: runner unit tests with tiny synthetic datasets proving metric calculations; regression-detection test (inject worse result, expect failure).
Accept: running `tools/eval` on the seed set produces a stored result and compares with baseline; benchmark runner executes on a device/emulator (EMULATOR-ONLY label allowed here) and writes a result file.

### PART 0.5 - Early risk spikes
Master: Stage 0 Part 0.5, section 19 | Depends: 0.2, 0.4 | Human gate: HG-DEVICE (run on real tablet), HG-OWNER (approve model downloads)
Goal: time-boxed, throwaway prototypes of the four riskiest assumptions with go/no-go notes.
Each spike report lives in `docs/spikes/SPIKE-<id>.md` and contains: question, method, metrics, pass/fail thresholds set BEFORE running, raw results, decision (go / no-go / go-with-conditions), follow-ups.
Tasks:
- T0.5.1 SPIKE-A local model on a tablet: minimal app loads one small quantized model through LiteRT-LM (and, if time-boxed allows, llama.cpp), answers a fixed prompt set, reports load time, TTFT, tokens/s, peak RAM, accelerator in use. Threshold example: TTFT <= 5 s, >= 5 tokens/s on the mid tablet, no OOM kill in 10 consecutive runs.
- T0.5.2 SPIKE-B PDF + OCR quality: extract text and structure from the seed PDFs (text PDF, scanned, equation-heavy, table-heavy); measure text accuracy, reading order, heading detection, OCR confidence, time per page.
- T0.5.3 SPIKE-C stylus + handwriting: capture strokes with pressure/time on a stylus-capable tablet; run one on-device handwriting recognizer on sample writing (several people/styles if available); measure recognition accuracy and latency; verify stroke storage fidelity.
- T0.5.4 SPIKE-D symbolic engine on Android: embed a candidate CAS/expression engine; solve/simplify/compare on the verified-math dataset; measure correctness, latency, APK size, licence.
- T0.5.5 Consolidate `docs/spikes/SUMMARY.md`: go/no-go per assumption, changes needed in Stage 1 plan, risk register updates (feeds Part 1.10 risk register).
Accept: four spike reports with real numbers (or clearly labelled blocked gates); summary written; any no-go has a fallback plan recorded in DECISION_LOG.md. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]
Notes: spike code lives under `docs/spikes/code/` or a throwaway module excluded from the product build; production code is written later.

### PART 0.6 - Decision log, project log and version registry
Master: Stage 0 Part 0.6, Rule 30, section 17.5 | Depends: 0.2 | Human gate: none
Goal: durable traceability.
Tasks:
- T0.6.1 Finalize `DECISION_LOG.md` template (ADR: id, date, status, context, options with evidence, decision, consequences, links to results). Record decisions D-001 (this plan structure and renumbering) and D-002 (placeholder app id) and any Stage 0 spike decisions.
- T0.6.2 Create `versions.json` with the twelve version entries (plan section 7.4) and a script `tools/bump_version.ps1` that updates an entry and prints which regression datasets to run.
- T0.6.3 Create `docs/PROJECT_LOG.md` (chronological, one line per stage gate and major event) and a "Master plan change proposals" section in DECISION_LOG.md.
- T0.6.4 Ensure PROGRESS.md is generated/kept in sync with the part list (`tools/gen_progress.py` regenerates the skeleton without losing status).
Accept: logs exist and are referenced from AGENTS.md; version registry is machine readable.

### STAGE 0 GATE
Deliverables: team/skills plan, working repo + CI, dependency map and schedule, evaluation + benchmark harness with seed datasets, four spike results, decision log.
Checkpoint (master): the team can run a benchmark and an evaluation dataset on a real device, and the riskiest assumptions have recorded go/no-go results. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]
Checklist: gate procedure of section 1.3 plus: `tools/check.ps1` green; harness regression detection proven; spike summary complete.

===========================================================================
# STAGE 1 - PRODUCT FOUNDATION AND TECHNICAL VALIDATION
===========================================================================
Purpose: decide what is built, for whom, on what hardware and models, and how teaching, memory and retrieval will work. Mostly documents, prototypes and measurements.

### PART 1.1 - Finalize product requirements
Master: Stage 1 Part 1.1, sections 1, 1A, 13A, 2 | Depends: 0.3 | Human gate: HG-OWNER (launch segment, language scope, feature scope, app name), HG-EXPERT optional
Goal: a PRD with acceptance criteria for every major feature, with owner decisions recorded.
Tasks:
- T1.1.1 Owner decision workshop doc `docs/decisions/launch-segment.md` offering 2-3 concrete options each (education level, curriculum/exam boards, primary subjects; the owner's stated default subjects are mathematics, physics and chemistry) with a recommendation and consequences (language, notation, safety). Record the owner's choice (D-003).
- T1.1.2 Language scope decision (UI, document, tutoring, speech languages) and the per-component language test plan (D-004).
- T1.1.3 Candidate feature decisions for section 13A (camera scan, flashcards, study planner, past-paper mode, accessibility supports, device migration/encrypted backup; lecture import deferred; teacher mode out; web clipping out) (D-005).
- T1.1.4 Final app name and package id (D-002 resolved) and rename script if different from the placeholder.
- T1.1.5 `docs/PRD.md`: user roles, core use cases (select-and-act, ask, voice, write, handwriting analysis, test generation, diagrams, revision), supported content types and import priority (PDF, images/scans, text/Markdown, then DOCX/slides), offline behaviour per feature, privacy expectations, out-of-scope list (consistent with plan section 0.4).
- T1.1.6 Feature IDs `F-001...` with acceptance criteria for every major feature (traceable to master sections) in `docs/features/FEATURES.md`. Each criterion is testable (Given/When/Then).
- T1.1.7 Ratify or change the default quantitative targets Q1-Q12 (plan section 5.3) in `docs/features/QUALITY_TARGETS.md`.
Accept: PRD and feature acceptance criteria exist; owner decisions D-002..D-005 are logged; targets ratified.

### PART 1.2 - Define the tablet experience
Master: Stage 1 Part 1.2, sections 13, 1A.4, 17A.1 | Depends: 1.1 | Human gate: HG-STUDENTS (first usability test), HG-DEVICE
Goal: validated UX for the reader-plus-tutor workflow on tablets.
Tasks:
- T1.2.1 UX spec `docs/ux/UX_SPEC.md`: navigation map (Home, Library, Notebook, AI Tutor, Testbook, Progress/Revision, Settings/Models/Memory), screen inventory, layouts for landscape/portrait/split-screen, touch targets, stylus interactions, keyboard use, accessibility (TalkBack, text scaling, contrast, dyslexia-friendly option, reduced clutter), empty/error/loading states.
- T1.2.2 Clickable prototype: Compose prototype module (throwaway, `docs/prototypes/`) of reader + tutor panel + selection toolbar (Explain, Test, Visualize, Expand, Shorten, Ask AI) with fake data.
- T1.2.3 Usability test kit `docs/research/usability-1/`: tasks, script, data-handling rules (no private content kept), standard usability questionnaire, issue log template.
- T1.2.4 Self-review walkthrough of the UX spec on the emulator now; queue sessions with real students (HG-STUDENTS) for the final tester round (D-010), then record issues, triage, update UX spec.
Accept: UX spec reflects findings; navigation validated; the tablet layouts for reader-plus-tutor are decided. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 1.3 - Confirm initial platform
Master: Stage 1 Part 1.3, section 3.1 | Depends: 0.5 | Human gate: none
Tasks:
- T1.3.1 ADR confirming Android/Kotlin/Compose; platform-specific code only behind interfaces; list of those interfaces.
- T1.3.2 Choose minSdk/targetSdk/compileSdk using runtime requirements (LiteRT-LM, ML Kit, FTS5/SQLite version on target Android versions, PdfRenderer behaviour) and the device matrix; record.
- T1.3.3 Verify Hilt, Room, WorkManager and the chosen libs work together in the skeleton; fix version conflicts.
- T1.3.4 Record cross-platform revisit trigger (only after the Android prototype works).
Accept: ADRs logged; skeleton builds with final SDK levels.

### PART 1.4 - Define device tiers
Master: Stage 1 Part 1.4, sections 3.6, 3B.1 | Depends: 0.1 | Human gate: HG-DEVICE
Tasks:
- T1.4.1 `tools/device-info` app/screen that records chipset, RAM (total/available), storage, Android version, GPU/NPU info exposed by the platform, battery capacity, thermal status support, stylus support, screen metrics, ABI, supported accelerators.
- T1.4.2 Device matrix `docs/devices/MATRIX.md` for each test tablet (entry/mid/high); never classify by RAM alone; include measured thermal behaviour from sustained inference runs.
- T1.4.3 Tier classifier design (`core/device`): rules plus measured micro-benchmark; spec for runtime recommendation.
- T1.4.4 Draft the feature matrix per tier (plan section 3B.1): Full/Reduced/Off for LLM size and context, reranker, concurrent models, voice, handwriting/math recognition, diagram/test generation, background indexing. Mark every cell `DRAFT` until measured in Part 2.10.
Accept: matrix lists real devices with measured values (or open gates); feature matrix draft exists. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 1.5 - Prototype local AI runtimes
Master: Stage 1 Part 1.5, sections 3.3-3.4 | Depends: 0.5, 1.4 | Human gate: HG-DEVICE, HG-OWNER (download approvals)
Tasks:
- T1.5.1 Read current LiteRT-LM Android/Kotlin docs; build the PoC app; list supported model formats, constraints, API surface; record limitations.
- T1.5.2 Build llama.cpp Android PoC (NDK/CMake, GGUF); same prompt set; compare.
- T1.5.3 Investigate AICore/Gemini Nano availability (optional); record device support; keep optional.
- T1.5.4 Run the common benchmark (load time, TTFT, tokens/s, RAM, battery, thermal) on all available devices; check constrained/structured output support and cancellation behaviour in each runtime.
- T1.5.5 `docs/runtimes/COMPARISON.md` with raw results and recommendation; ADR for primary + fallback runtime.
Accept: at least one runtime demonstrates local inference on a target tablet with recorded numbers. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 1.6 - Research candidate language models
Master: Stage 1 Part 1.6, section 3.5 | Depends: 1.5, 0.4 | Human gate: HG-OWNER (approve model downloads), HG-DEVICE
Tasks:
- T1.6.1 Candidate list (verify current availability): licence, size, quantization formats, context length, language support, intended use.
- T1.6.2 Run the SAME task set on each: instruction following, grounded answering with citations, structured-output reliability, maths/reasoning, tutoring-style hints, test question generation, rubric grading, summarization, multi-turn consistency, language support per launch language.
- T1.6.3 Measure TTFT, tokens/s, RAM, battery, thermal per device tier; test quantization impact on quality.
- T1.6.4 Shortlist per tier with a licence review (redistribution via catalogue allowed? attribution? use restrictions?) in `docs/models/SHORTLIST.md`.
Accept: shortlist with measured evidence and licence verdicts; no model chosen on parameter count alone.

### PART 1.7 - Research specialized models
Master: Stage 1 Part 1.7, sections 3.7, 6A.2 | Depends: 0.5 | Human gate: HG-DEVICE, HG-ASSET
Tasks:
- T1.7.1 Embeddings: candidate small multilingual models; measure retrieval quality on the seed gold set (recall@k), latency, RAM, size, runtime support.
- T1.7.2 Vector index options: sqlite-vec on Android (build, maturity, licence), flat scan, ANN; measure query latency and memory at 10k/100k/1M vectors.
- T1.7.3 OCR candidates on scanned seed pages (accuracy, speed, languages).
- T1.7.4 Handwriting and math-recognition candidates (accuracy on sample sets, offline, size).
- T1.7.5 Speech-to-text and text-to-speech candidates, offline, per launch language (WER, latency, voices, battery).
- T1.7.6 Symbolic/numeric verification engine candidates (feeds SPIKE-D).
- T1.7.7 Optional reranker candidates.
- T1.7.8 For each component record: offline? replaceable? licence? size? per-language support? Put in `docs/models/SPECIALIZED.md`.
Accept: shortlist per component with data; each is replaceable behind its provider interface.

### PART 1.8 - Offline, privacy and content-safety requirements
Master: Stage 1 Part 1.8, sections 14, 14A, 2.1, 15.4 | Depends: 1.1 | Human gate: HG-OWNER
Goal: fix what runs offline, what is never uploaded, how the tutor stays educational, and that nothing copyrighted or unlicensed ships.
Tasks:
- T1.8.1 Offline requirements table: every feature -> must work offline / optionally online / never uploaded. Default: everything core offline; model/catalogue download is the only network use.
- T1.8.2 Data classification and "never upload" list (documents, notes, answers, handwriting, audio, memory, conversations). Any optional cloud or telemetry is off by default.
- T1.8.3 Educational-scope boundaries: the tutor stays on study topics (the launch subjects), politely declines unrelated or harmful requests, does not over-refuse legitimate educational content, and uses no manipulative engagement.
- T1.8.4 Content-safety spec: distress/self-harm handling, harassment, inappropriate requests, not over-refusing educational content, a static region-neutral crisis-help message asset, over-reliance/wellbeing behaviours.
- T1.8.5 Copyright policy: the app ships no copyrighted books, papers or datasets; users import their own files; DRM-protected files are not circumvented (explain to the user); fonts, icons, sounds and sample content are original or openly licensed with the licence recorded.
- T1.8.6 Licence inventory file `docs/licences/INVENTORY.md` (models, OCR, speech, math engine, fonts, libs) and the process that keeps it current. Redistribution terms of every model are checked before it enters the catalogue.
- T1.8.7 Untrusted-content / prompt-injection threat model and tool-permission boundaries.
Accept: requirements table, safety spec, copyright policy and licence inventory exist.

### PART 1.9 - Research teaching methods
Master: Stage 1 Part 1.9, section 6 | Depends: 1.1 | Human gate: HG-EXPERT (educator review)
Goal: draft the built-in teaching-strategy specification from credible research.
Tasks:
- T1.9.1 For EACH area: retrieval practice, spaced practice, interleaving, worked examples, scaffolding and fading, formative assessment and feedback, self-explanation, metacognition/self-regulated learning, transfer, prerequisite and misconception diagnosis, cognitive load/clarity, explicit instruction: write `docs/teaching/research/<area>.md` using the 10-step conversion (problem addressed; credible sources; when useful; limits/when inappropriate; AI behaviour; example prompts/workflows; test cases; evaluation; approved rule; versioned inclusion). Cite real sources only (start with those listed in master section 20); record URLs and access date; mark any claim you could not verify.
- T1.9.2 Strategy library schema `teaching-library/schema/strategy.schema.json` with all fields of master 6.2 (id, version, name, purpose, objective, task types, conditions, required context, procedure, example language, when not to use, expected response, success evaluation, research refs, limitations).
- T1.9.3 Draft strategies (first 20-30) as `teaching-library/strategies/*.json`, plus draft hint-ladder spec (levels 1-6), teaching modes (Learn With Me, Explain Clearly, Practice, Exam Practice, Quick Answer, Deep Dive) and adaptive explanation levels.
- T1.9.4 Draft test cases per strategy for later datasets (scenarios and expected behaviour).
- T1.9.5 Optional teacher review package and feedback log (HG-EXPERT).
- T1.9.6 Explainer rulebook: use online research (credible sources, URLs and access dates recorded, summarized in your own words, nothing copied wholesale) to write the rules the local AI follows to explain well: structure of a good explanation, depth levels, analogies, worked examples, how to check understanding, how to shorten and expand without losing meaning. Store as versioned rule files in `teaching-library/` (data, not code). Repeat per launch subject in Part 6.9.
Accept: draft teaching specification with traceable research notes; educator review requested or completed.

### PART 1.10 - Technical specification
Master: Stage 1 Part 1.10, sections 3, 4, 5, 14, 17 | Depends: 1.1-1.9 | Human gate: HG-OWNER (approve spec)
Tasks:
- T1.10.1 Architecture diagrams (Mermaid in `docs/architecture/`): layers, module graph, runtime flows (import, retrieval, answer, memory update, test generation, handwriting, voice).
- T1.10.2 Data model: all entities of master 4.3 (UserSettings through BackupRecord) with fields, keys, indexes, migration plan; Room schema draft in `docs/data/DATA_MODEL.md`. Include chunk metadata (document_id, document_version_id, chunk_id, pages, section path, block type, text, confidence, prev/next, parent, embedding model/version, parser/index version, content hash) and memory provenance fields.
- T1.10.3 Final provider interface signatures (plan section 8) and error model.
- T1.10.4 Model shortlist, device matrix, feature matrix, teaching framework draft, security requirements (storage, keys, logs, exports, deletion semantics), acceptance tests list per stage.
- T1.10.5 Risk register `docs/RISKS.md` (master risks 1-18 + spike findings) with owners and mitigations; staged acceptance criteria.
- T1.10.6 Deletion semantics doc (what is deleted with a document: chunks, embeddings, summaries, citations, caches; student notes preserved unless the user chooses).
- T1.10.7 Update this plan's later parts if findings require (record as DECISION_LOG entries; never edit the master).
Accept: specification set complete; owner approves.

### STAGE 1 GATE
Deliverables: PRD, UX prototype, device matrix, runtime/model shortlist, data architecture, teaching strategy draft with research notes, risk register, staged acceptance criteria.
Checkpoint (master): the team can explain the product, demonstrate local inference on at least one target tablet, identify realistic hardware constraints and describe how teaching, memory and retrieval work. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

===========================================================================
# STAGE 2 - LOCAL AI ENGINE, MODEL MANAGEMENT AND EARLY VERTICAL SLICE
===========================================================================
Purpose: a replaceable local-inference engine with lifecycle and model management (Parts 2.1-2.10), then a thin end-to-end slice of "import PDF, ask, cited answer" (Parts 2.11-2.16) to prove the core loop early. Slice code may be replaced later; the findings are kept.

### PART 2.1 - Application architecture
Master: Stage 2 Part 2.1, section 3.2 | Depends: 1.10 | Human gate: none
Tasks:
- T2.1.1 Implement `core/model` domain types for runtime-independent concepts (ModelAsset, ModelSession, GenerationRequest/Event, ProviderCapabilities, DeviceProfile, error types) per plan section 8.
- T2.1.2 Implement `core/device`: memory/storage/battery/thermal probes, tier classifier, memory-pressure observer (`ComponentCallbacks2`), power-save and thermal-status listeners exposed as Flows.
- T2.1.3 Implement `core/common`: AppResult/error hierarchy, dispatchers provider, clock, id generator, content-free logger.
- T2.1.4 Implement `core/storage`: app-private file store (atomic write via temp+rename, checksum helpers, free-space checks, quota accounting), directory layout from master 4.2 (`database/`, `documents/{id}/`, `memory/`, `sessions/{id}/`, `models/`, `exports/`).
- T2.1.5 DI wiring in `app`: bind interfaces to implementations; feature modules see only interfaces.
Tests: unit tests for classifiers (table-driven), atomic-write crash simulation, memory-pressure flow.
Accept: no model-specific code in UI modules (architecture test); storage layout created on first run.

### PART 2.2 - Integrate the primary runtime
Master: Stage 2 Part 2.2, section 3.3 | Depends: 2.1, 1.5 | Human gate: HG-DEVICE
Tasks:
- T2.2.1 Re-read current LiteRT-LM Android/Kotlin docs; confirm supported model formats and requirements; record in an ADR.
- T2.2.2 Implement `ai/litert` provider behind `LanguageModelProvider`: load, create session, generate (streaming), cancel, unload, capability reporting (context length, accelerator, constrained decoding support).
- T2.2.3 Map runtime exceptions to the typed error model (model missing/corrupt, unsupported device, OOM, runtime crash, cancelled).
- T2.2.4 Provide a `FakeLanguageModelProvider` (deterministic, scriptable) for tests of everything above the runtime.
Tests: provider contract test suite (same tests run against fake and real provider on device): streaming order, cancellation, unload, reuse, error mapping.
Accept: a real model answers a prompt on a target tablet through the interface only. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 2.3 - Load a compatible local model
Master: Stage 2 Part 2.3, sections 3.5, 3B.3 | Depends: 2.2 | Human gate: HG-OWNER (approve model/licence), HG-DEVICE
Tasks:
- T2.3.1 Choose the first catalogue model(s) from the shortlist; verify licence allows use and (if bundled in a catalogue) redistribution; show licence text in the UI flow.
- T2.3.2 Model asset format: `ModelAsset { id, version, family, quantization, sizeBytes, sha256, contextLength, languages, licenceId, minRamMb, supportedProviders, accelerators }`.
- T2.3.3 Pre-load validation: checksum, size, free storage, device compatibility (tier + RAM headroom), licence acceptance recorded.
- T2.3.4 Support two delivery paths: side-load from file/USB/SD (offline install) and download (Part 2.9). Verify model integrity after copy.
- T2.3.5 Load/unload flow with progress states and clear error states.
Accept: model loads only after validation; corrupt/partial files are rejected with a recoverable error.

### PART 2.4 - Model input and streaming output
Master: Stage 2 Part 2.4 | Depends: 2.2 | Human gate: none
Tasks:
- T2.4.1 Prompt submission API with message roles, system prompt id@version, sampling presets, max tokens, stop sequences.
- T2.4.2 Token streaming to UI as `Flow`, back-pressure safe; throttle recomposition (batch tokens per frame).
- T2.4.3 Cancellation (user stop, navigation away, backgrounding) that actually stops compute and releases session state.
- T2.4.4 Error reporting to UI with retry options; "thinking/generating" states.
- T2.4.5 Structured-output hooks: pass optional JSON schema/grammar to the provider where supported; otherwise fallback to prompt-instructed JSON validated by the reliability layer (Part 2.7).
- T2.4.6 Token counting (provider-native or estimator) to enforce context budgets.
Tests: cancellation mid-stream leaves no leaked session; UI stays responsive (frame-time benchmark while generating); streaming ordering.
Accept: responsive streaming and cancel on a real tablet. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 2.5 - Conversation sessions
Master: Stage 2 Part 2.5, section 4.1D | Depends: 2.4, 1.10 | Human gate: none
Tasks:
- T2.5.1 Entities `Conversation`, `ConversationMessage`, `SessionSummary` in Room with migrations.
- T2.5.2 Session manager: start, resume, clear, list; session identifiers; bounded context = recent N messages (by tokens) + rolling summary.
- T2.5.3 Rolling summarization: when the window exceeds budget, summarize older turns via the model (with schema-validated output) and store `SessionSummary`; keep a deterministic fallback (truncate with notice) if the model fails.
- T2.5.4 Clear-session and export-conversation functions.
Tests: window never exceeds budget; summary replaces old turns; resume after process death restores state.
Accept: long conversation stays within context; session survives app restart.

### PART 2.6 - Model lifecycle management
Master: Stage 2 Part 2.6, sections 3.5, 15.2 | Depends: 2.2, 2.1 | Human gate: HG-DEVICE
Tasks:
- T2.6.1 `ModelLifecycleManager`: single owner of loaded models; states (Unloaded, Loading, Ready, Busy, Unloading, Failed); only one large model at a time; mutual exclusion with embedding/speech models unless measured safe.
- T2.6.2 Triggers: unload on memory pressure (TRIM_MEMORY levels), on idle timeout, on low battery/thermal critical; reload lazily on next request.
- T2.6.3 Handle app backgrounding during inference (cancel or finish per policy); restore UI state.
- T2.6.4 Handle low-memory kill/restart: detect unclean shutdown, mark model "needs reload".
- T2.6.5 Expose status (loaded model, RAM use estimate, accelerator) to the Settings/Model manager.
Tests: simulated memory pressure; rapid load/unload cycles (no leak); concurrent request serialization.
Accept: no crash on repeated load/unload and on background/foreground during generation (device run). [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 2.7 - Runtime/provider abstraction and reliability-layer foundation
Master: Stage 2 Part 2.7, sections 3.4, 3A | Depends: 2.2, 1.10 | Human gate: none
Tasks:
- T2.7.1 Finalize all provider interfaces in `core/ai-api` (plan section 8.1) with documentation and contract test suites.
- T2.7.2 Implement llama.cpp provider in `ai/llamacpp` ONLY if the spikes kept it as fallback; otherwise implement a second `FakeProvider` to prove swappability and record the ADR.
- T2.7.3 `core/reliability`: (a) `SchemaValidator` with JSON schema support; (b) `StructuredGenerator` = generate -> validate -> bounded retries with a repair prompt -> deterministic fallback; (c) `VerificationPass` interface (citation check, groundedness check, consistency check); (d) fallback registry (templated hint, "could not verify" message); (e) reliability metrics (schema-valid, retries, verification failures, abstentions) as content-free counters exposed to the harness.
- T2.7.4 Criticality tiers A/B/C helper: API makes it hard to persist a Tier A result without a recorded check (type-level "Verified<T>" or equivalent).
- T2.7.5 Prompt-injection guard primitives: `UntrustedText` type for document/OCR/handwriting text, delimiters, and instruction-stripping policy in prompt builders.
Tests: swapping providers via DI changes no feature code; structured-output property tests (malformed JSON, extra fields, truncated output) reach fallback; metrics counted.
Accept: provider swap proven; reliability layer ready for use by later stages.

### PART 2.8 - Test hardware acceleration
Master: Stage 2 Part 2.8 | Depends: 2.2 | Human gate: HG-DEVICE
Tasks:
- T2.8.1 Measure CPU vs GPU vs NPU/other accelerator paths where the runtime exposes them: tokens/s, TTFT, power, thermal, RAM, quality parity.
- T2.8.2 Verify actual accelerator use (profiling/log evidence), not just a setting; record when a setting silently falls back.
- T2.8.3 Auto-select the best working path per device with a safe fallback to CPU; cache the choice in the capability profile with invalidation on OS/runtime update.
- T2.8.4 Record per-device findings in `docs/devices/ACCELERATION.md`.
Accept: acceleration behaviour documented with real data; fallback path proven. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 2.9 - Model manager
Master: Stage 2 Part 2.9, sections 3.5, 3B, 13.9 | Depends: 2.3, 2.6 | Human gate: HG-OWNER (catalogue hosting decision)
Tasks:
- T2.9.1 Model catalogue file `model_catalog.json` (versioned, signed or checksummed) with entries per `ModelAsset`; local copy in app-private storage; no remote requirement to use installed models.
- T2.9.2 Download service (WorkManager): storage check first, resumable (HTTP range), checksum verification, pause/cancel, Wi-Fi-only option, progress, integrity failure handling, atomic install.
- T2.9.3 Compatibility assessment per model per device (tier classifier + RAM headroom + runtime support); recommended model selection; manual override for advanced users with warnings.
- T2.9.4 UI (`feature/settings`): installed/available models, sizes, compatibility, recommended badge, download progress, update, remove, rollback to previous version, current memory use and status, licence display.
- T2.9.5 Offline install-from-file flow (schools/low connectivity).
- T2.9.6 Update/rollback: keep previous version until the new one validates; versioned directory layout.
Tests: interrupted download resumes; corrupted file rejected; low storage blocks download with explanation; rollback restores working model.
Accept: user can install, recommended-select, remove and roll back a model offline or online without crashes.

### PART 2.10 - Benchmark local inference
Master: Stage 2 Part 2.10, sections 3.6, 15.1 | Depends: 2.8, 2.9, 0.4 | Human gate: HG-DEVICE (all tiers available)
Tasks:
- T2.10.1 Run the benchmark suite (load time, TTFT, tokens/s, peak RAM, battery drain per 10 min, thermal throttling over a 20 min run, response quality on the task set) for each shortlisted model/quantization on each device tier.
- T2.10.2 Publish `docs/eval-results/stage2-benchmark/REPORT.md` with tables, charts, methodology, device conditions (battery %, temperature, other apps).
- T2.10.3 Fix the feature matrix (plan section 3B.1) cells from measurement; update `versions.json` and the catalogue's recommended model per tier.
- T2.10.4 Decide default model per tier and context length; log ADR.
Accept: repeatable benchmark report; feature matrix cells for LLM size/context are measured, not draft.

### PART 2.11 - Slice: minimal import
Master: Stage 2.5 Part 2.5.1 | Depends: 2.1 | Human gate: none
Tasks:
- T2.11.1 Import one text-based PDF via the system file picker (SAF); validate type and size; copy to app-private storage; compute SHA-256; keep the original unchanged.
- T2.11.2 Extract page text with the PDF library chosen in SPIKE-B; store pages in Room (`DocumentPage`).
- T2.11.3 Progress and failure states; retry.
Tests: duplicate import detected by hash; corrupt PDF handled.
Accept: a PDF imports offline and its page text is stored.

### PART 2.12 - Slice: minimal chunking and keyword retrieval
Master: Stage 2.5 Part 2.5.2 | Depends: 2.11 | Human gate: none
Tasks:
- T2.12.1 Split by page and detected headings into chunks with page numbers; store `DocumentChunk` rows.
- T2.12.2 FTS5 virtual table over chunk text; verify FTS5 availability and tokenizer behaviour on target Android versions (fallback plan if not available).
- T2.12.3 Keyword retrieval function returning ranked chunks with snippets.
Tests: exact-phrase and multi-word queries; accent/case handling per launch language.
Accept: keyword search returns correct page for known queries (seed set).

### PART 2.13 - Slice: minimal vector retrieval
Master: Stage 2.5 Part 2.5.3 | Depends: 2.12, 1.7 | Human gate: HG-DEVICE
Tasks:
- T2.13.1 Integrate the shortlisted embedding model through `EmbeddingProvider`; batch embedding with progress; store vectors with model/version metadata.
- T2.13.2 Simple vector search (flat scan) behind a `VectorIndex` interface; query embedding uses query-kind prefix if the model requires it.
- T2.13.3 Compare keyword-only vs vector-only vs naive hybrid on the seed retrieval set; record recall@k/MRR.
Accept: comparison report stored; chosen minimal retrieval path logged.

### PART 2.14 - Slice: grounded answer with citations and abstention
Master: Stage 2.5 Part 2.5.4, sections 5.8-5.9 | Depends: 2.13, 2.7 | Human gate: none
Tasks:
- T2.14.1 Prompt template `grounded_answer@v0` (stored as versioned asset): instructions to use only provided passages, cite as [C#], abstain when not found, treat passages as untrusted data.
- T2.14.2 Output schema `{answer, citations[{citationId, quote?}], notFound:boolean}` validated via `StructuredGenerator`.
- T2.14.3 Citation verifier: every cited id exists in context; quotes match source text after normalization; invalid citations trigger retry then abstention/fallback message.
- T2.14.4 "Not found" handling: if retrieval scores are below a threshold or the model says so, return a clear "the indexed material does not contain this" response.
Tests: seed questions with known answers; unanswerable questions abstain; injected instruction in a passage is ignored.
Accept: harness run records groundedness, citation correctness and abstention numbers.

### PART 2.15 - Slice: minimal tablet interface
Master: Stage 2.5 Part 2.5.5 | Depends: 2.14, 1.2 | Human gate: HG-DEVICE
Tasks:
- T2.15.1 Reader (rendered PDF pages) beside a chat panel; landscape split.
- T2.15.2 Chat shows streamed answer and tappable citations that open the cited page with the passage highlighted.
- T2.15.3 Visible states: indexing, model loading, generating, not-found, error.
Accept: end-to-end flow works on a tablet with the internet disabled. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 2.16 - Slice evaluation and learning
Master: Stage 2.5 Part 2.5.6, section 17A.1 | Depends: 2.15 | Human gate: HG-STUDENTS, HG-DEVICE
Tasks:
- T2.16.1 Run the harness on the seed books; record latency, quality, failure modes per tier.
- T2.16.2 Usability session with 3-5 real students (kit from Part 1.2); record issues.
- T2.16.3 Write `docs/slice/FINDINGS.md`: what worked, what failed, what must change in Stages 3-5 plans (chunk size, retrieval depth, prompt style, UX), model/tier adjustments.
- T2.16.4 Update later parts of this plan accordingly through DECISION_LOG entries (never silently).
Accept: findings doc exists and drives concrete changes.

### STAGE 2 GATE
Deliverables: offline local inference, provider abstraction + reliability layer, lifecycle manager, model catalogue/manager, benchmark report, working vertical slice, slice findings.
Checkpoints (master): a supported tablet loads a local model, answers offline, streams, preserves a bounded session and recovers from model errors; a student can ask about an imported book offline and get a cited answer, and the team knows the main failure modes.

===========================================================================
# STAGE 3 - DOCUMENT INTELLIGENCE AND LOCAL KNOWLEDGE ENGINE
===========================================================================
Purpose: full, reliable ingestion and retrieval of the student's library with page-aware citations.

### PART 3.1 - File import
Master: Stage 3 Part 3.1, sections 5.1-5.2, 5.11 | Depends: 2.16 | Human gate: HG-ASSET (test files)
Tasks:
- T3.1.1 Import pipeline as a WorkManager job state machine: Validate -> Copy -> Hash -> Detect(text/OCR) -> Parse -> Structure -> Chunk -> Embed -> Index -> Validate -> Complete. Each stage persisted in `IndexJob` so it resumes after kill/restart.
- T3.1.2 PDF first: file type/size/permission validation, duplicate detection by content hash, encrypted/DRM detection (explain, do not circumvent), unreadable/empty PDF handling.
- T3.1.3 Entities: Document, DocumentVersion, DocumentPage, with parser/index versions and file hash; original file immutable.
- T3.1.4 Multi-file and folder import; progress UI hooks; cancel; retry failed.
- T3.1.5 After PDF is stable: image import (JPEG/PNG/WebP photos of pages -> OCR), plain text and Markdown, then DOCX and slides if feasible (each behind a `DocumentParser` interface registered by MIME type).
- T3.1.6 (13A) Camera capture/scan: page detection, de-skew, multi-page capture into one document, feeding the OCR route; stored as images + derived PDF/page set.
- T3.1.7 Incremental re-index on file change: detect by hash/version, re-process only changed pages/sections, invalidate affected chunks/embeddings, keep IDs for unchanged content.
Tests: kill app at each pipeline state and verify resume; duplicate import; very large PDF memory use (streaming page by page); permission revoked mid-import.
Accept: robust import of PDFs and images with resumable state; originals untouched (hash verified).

### PART 3.2 - Parsing and OCR routing
Master: Stage 3 Part 3.2 | Depends: 3.1 | Human gate: HG-DEVICE (OCR speed)
Tasks:
- T3.2.1 Per-page decision: embedded text vs scanned (text density, font presence, image coverage); mixed documents handled page by page.
- T3.2.2 Embedded text extraction preserving reading order, columns, hyphenation repair, ligatures, headers/footers detection.
- T3.2.3 OCR via `OCRProvider` for scanned pages only; language selection; preprocessing (deskew, contrast); confidence per block; page render DPI policy tuned for speed/accuracy.
- T3.2.4 Record extraction confidence and failures per page; low-confidence pages flagged for the student ("this page may be unreliable").
- T3.2.5 Formula-aware extraction hook (math regions detected and stored as `blockType=formula` with image crop + best-effort text; deeper handling in Stage 6).
- T3.2.6 Table detection hook storing cell structure when possible.
Tests: eval on the seed scanned/equation/table PDFs: text accuracy (CER/WER vs ground truth), reading order score, OCR confidence calibration.
Accept: parsing quality meets thresholds set in QUALITY_TARGETS; failures are explicit.

### PART 3.3 - Document structure reconstruction
Master: Stage 3 Part 3.3 | Depends: 3.2 | Human gate: none
Tasks:
- T3.3.1 Use PDF outline/bookmarks and TOC pages when present; otherwise infer headings by font size/weight/spacing/numbering patterns; build `DocumentSection` hierarchy with page ranges.
- T3.3.2 Detect paragraphs, lists, tables, figures and captions, definitions and callouts (heuristics + optional model assist, validated).
- T3.3.3 Store navigation references (section -> page) and `structure.json` snapshot (derived).
- T3.3.4 Document summary and concept-entity extraction hooks (definitions, formulas, key terms) stored as derived data with provenance (model/version), clearly labelled AI-derived.
Tests: heading detection precision/recall on the seed documents; hierarchy validity (no orphans/overlaps).
Accept: section tree usable for navigation and chunk parenting.

### PART 3.4 - Source-aware chunking
Master: Stage 3 Part 3.4, sections 5.3-5.4 | Depends: 3.3 | Human gate: none
Tasks:
- T3.4.1 Chunker: split by chapter/heading/paragraph/logical block first; token limit as a boundary (use the embedding model's tokenizer); limited overlap only where it prevents loss.
- T3.4.2 Keep together: definitions with explanations, formulas with conditions and nearby text; preserve tables; treat code, equations and lists as special blocks.
- T3.4.3 Metadata on every chunk: document_id, document_version_id, chunk_id, page_start/end, section path, block type, text, extraction confidence, previous/next ids, parent section id, embedding model/version, parser/index version, content hash.
- T3.4.4 Parent-section expansion API and neighbour expansion API.
- T3.4.5 Stable chunk ids derived from content+position so unchanged chunks keep ids across re-index.
- T3.4.6 Tune chunk size/overlap against the retrieval evaluation set, not guesses; record in `chunking_config` version.
Tests: golden chunk outputs for fixtures; invariants (no empty chunks, coverage of all text, ordering).
Accept: chunk quality measured by retrieval metrics; config versioned.
Slice findings (D-035): chunks small enough that a highlight marks a passage, not most of a page.

### PART 3.5 - Local embedding model integration
Master: Stage 3 Part 3.5 | Depends: 3.4, 2.13 | Human gate: HG-DEVICE
Tasks:
- T3.5.1 Production `EmbeddingProvider` implementation (model chosen in 1.7) with batching, quantization if supported, memory-aware scheduling (never concurrent with the LLM unless measured safe).
- T3.5.2 `EmbeddingMetadata`: model id, version, dimension, normalization, created_at per vector set; rebuild plan if the model changes.
- T3.5.3 Throughput measurement (chunks/s per tier) and background scheduling policy (charging/idle/thermal aware).
- T3.5.4 Multilingual/cross-lingual behaviour tested with the language scope.
Accept: embeddings generated offline; re-embed on model change works.

### PART 3.6 - Full-text and vector indexes
Master: Stage 3 Part 3.6, sections 5.5, 5.11 | Depends: 3.5 | Human gate: none
Tasks:
- T3.6.1 FTS5 index with proper tokenizer/unicode/diacritics handling; indexes derive from durable chunk text (rebuildable).
- T3.6.2 Vector index per decision from 1.7 behind `VectorIndex`; persisted on disk, memory-mapped or paged; supports filtering by document/section/subject.
- T3.6.3 Index lifecycle: build, incremental update, delete-by-document, rebuild-all, integrity check (counts match chunks; checksum), corruption detection and automatic rebuild.
- T3.6.4 Mark a document searchable only after all indexes validate; never expose partial indexes as complete.
- T3.6.5 Metadata filtering (document, folder, chapter, page range, block type, source label).
Tests: kill during indexing; corrupt index file -> detect -> rebuild; delete document removes chunks, vectors, FTS rows, summaries.
Accept: indexes rebuildable from durable data; deletion leaves no orphans.

### PART 3.7 - Hybrid retrieval
Master: Stage 3 Part 3.7, sections 5.6-5.7 | Depends: 3.6 | Human gate: none
Tasks:
- T3.7.1 Query classifier/router (rule-based first, model-assisted only if beneficial): exact phrase/formula -> FTS first; concept explanation -> hybrid; learning-memory question -> memory DB; counts -> SQL; definition location -> FTS + page metadata; comparison -> multi-section; ambiguous multi-part -> decomposition.
- T3.7.2 Run keyword and vector retrieval (parallel when useful), merge with Reciprocal Rank Fusion, apply metadata filters.
- T3.7.3 Optional reranking with the shortlisted reranker, enabled only if the benchmark shows a gain at acceptable latency on the tier (feature-matrix controlled).
- T3.7.4 Query rewriting/decomposition only where measured to help.
- T3.7.5 Retrieval across selected books/folders/entire library (`RetrievalScope`), with source diversity controls.
Tests: eval suite runs per route; latency per tier; routing accuracy.
Accept: hybrid beats single-path baselines on the gold set (or logged why not).
Slice findings (D-035): "what is on page N" and "this document" questions were refused; route them to document structure.

### PART 3.8 - Context assembly
Master: Stage 3 Part 3.8, section 5.8, 8.3 | Depends: 3.7, 2.4 | Human gate: none
Tasks:
- T3.8.1 `ContextAssembler`: deduplicate overlapping passages; expand strongest chunks to parent heading/adjacent chunks; include prerequisites; drop low-confidence/irrelevant chunks; choose a small diverse set.
- T3.8.2 Budgeting: real context window of the loaded model minus reserve for answer and conversation; summaries used only for navigation, never as sole evidence.
- T3.8.3 Source labels (original/student_note/ai_summary/inference) and citation ids on every item.
- T3.8.4 Produce `ContextPackage` (plan section 8.3) deterministic and unit-testable; include memory slots (filled by Stage 5/10 retrieval).
Tests: budget never exceeded; dedup works; ordering and ids stable.
Accept: compact, cited evidence package for any query within budget.

### PART 3.9 - Grounded answers and citations
Master: Stage 3 Part 3.9, section 5.9 | Depends: 3.8, 2.14 | Human gate: none
Tasks:
- T3.9.1 Promote the slice prompt to `grounded_answer@v1` with source-vs-explanation separation in the output (quoted source wording vs AI explanation marked).
- T3.9.2 Citation verification pass (existence + quote match + support check via groundedness verification); invalid/unsupported claims removed or flagged.
- T3.9.3 Abstention and conflicting-source responses ("sources disagree": show both with their citations).
- T3.9.4 UI contract: citation chips open reader at page/section with the passage highlighted; "show retrieved passages" inspector for the student.
- T3.9.5 Never invent page numbers (page numbers come only from `SourceRef`).
Tests: groundedness dataset; conflicts dataset; abstention dataset.
Accept: Q2/Q3 targets measured and met or logged.
Slice findings (D-035): reduce false refusals on reworded questions; answers must keep the key value or formula; reconsider the unchecked draft.

### PART 3.10 - Retrieval evaluation suite (extends the Part 0.4 harness)
Master: Stage 3 Part 3.10, section 5.12 | Depends: 3.9, 0.4 | Human gate: HG-EXPERT (sample review)
Tasks:
- T3.10.1 Expand gold sets to the full library variety (formats, languages, conflicts, cross-document questions).
- T3.10.2 Metrics: recall@k, precision@k, MRR/nDCG, citation correctness, answer groundedness, correct abstention, retrieval latency, memory and storage use.
- T3.10.3 Wire into `tools/check.ps1` (fast subset) and a full nightly-style script; regression gate on parser/chunker/embedding/retrieval version bumps.
- T3.10.4 Human audit of a sample (HG-EXPERT) to validate automatic groundedness judgments.
Accept: baseline stored; any change to parser/chunker/embedder/retriever re-runs it automatically.

### STAGE 3 GATE
Deliverables: PDF (and image) ingestion pipeline, structure + chunk storage, FTS + vector search, hybrid retrieval, page-aware citations, retrieval evaluation dataset.
Checkpoint (master): a student imports a book, disconnects, asks questions and receives answers supported by the correct passages and pages (device airplane-mode run recorded). [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

===========================================================================
# STAGE 4 - DIGITAL LEARNING WORKSPACE
===========================================================================
Purpose: reader, library, annotations, notebook, stylus and split-screen study. Basic workspace operations must work without AI.

### PART 4.1 - Dashboard
Master: Stage 4 Part 4.1, section 13.2 | Depends: 3.1, 2.9 | Human gate: none
Tasks:
- T4.1.1 Dashboard sections: continue studying, recent documents, current goals (empty until Stage 10), suggested revision (placeholder until Stage 10), recent tests (placeholder until Stage 7), model/offline status, indexing/download status.
- T4.1.2 Reactive data sources (Room Flows); loading/empty/error states; tablet grid layouts.
Tests: Compose UI tests for states; screenshot tests for landscape/portrait.
Accept: dashboard reflects real library and model status.

### PART 4.2 - Library and folder management
Master: Stage 4 Part 4.2, sections 13.3, 14.4 | Depends: 3.1 | Human gate: none
Tasks:
- T4.2.1 Folders (create/rename/move/nest), subjects, tags; archive; delete with the deletion semantics from Part 1.10 (confirm dialog listing what is deleted: chunks, embeddings, summaries, caches; student notes preserved unless chosen).
- T4.2.2 Library search (titles, folders, full-text across documents using existing FTS), filters, sort, indexing status and per-document error with retry.
- T4.2.3 Select which documents/folders are included in AI queries (`RetrievalScope` picker).
- T4.2.4 Export original files and derived data (documents, notes, learning data later) to user-chosen locations.
Tests: delete leaves no orphans; folder moves keep ids; large libraries paginate (1,000+ documents benchmark).
Accept: manage a library without data loss; scope picker feeds retrieval.

### PART 4.3 - Document reader
Master: Stage 4 Part 4.3, section 13.4 | Depends: 3.1 | Human gate: HG-DEVICE
Tasks:
- T4.3.1 PDF page rendering with the chosen library: continuous/paged modes, pinch-zoom, fast page jump, thumbnails, outline/TOC navigation, memory-bounded page cache, tile rendering for large pages.
- T4.3.2 Text selection with preserved source coordinates (character boxes -> `SourceRef` with page, char range, bbox); handle scanned pages (OCR boxes) and image documents.
- T4.3.3 In-document search with hit highlighting, plus library-wide search jump.
- T4.3.4 Bookmarks and reading progress (page, scroll, time), resume where left.
- T4.3.5 Support non-PDF content views (text/Markdown/DOCX-derived) with consistent selection model.
- T4.3.6 Performance: navigation <= 200 ms target (Q7); no jank scrolling.
Tests: selection coordinate accuracy; rendering memory under stress; rotation/split-screen state retention.
Accept: reading experience smooth on mid-tier tablet; selection yields exact SourceRef. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 4.4 - Highlighting and annotations
Master: Stage 4 Part 4.4 | Depends: 4.3 | Human gate: none
Tasks:
- T4.4.1 Annotation model with page-normalized coordinates independent of render scale (`Annotation { id, documentId, versionId, page, type(highlight|note|underline|bookmark), quads/rects, color, text?, createdAt }`) stored separately from the PDF (original never modified).
- T4.4.2 Highlight colors, notes on highlights, delete/edit, list view of annotations per document with jump-to-page.
- T4.4.3 Re-anchoring when a document version changes (match by text + position; mark unresolved).
- T4.4.4 Link annotations to notebook pages and to AI actions (context for later questions).
Tests: coordinates correct across zoom/rotation; migration across document versions.
Accept: annotations persist and render correctly; original file hash unchanged.

### PART 4.5 - Contextual action toolbar
Master: Stage 4 Part 4.5, sections 7, 13.4 | Depends: 4.3 | Human gate: none
Tasks:
- T4.5.1 Selection toolbar with Explain, Test, Visualize, Expand, Shorten, Ask AI (+ Highlight, Copy, Add note). Stylus/finger-friendly placement; keyboard shortcuts.
- T4.5.2 `ActionRequest { action, selection(SourceRef + text), surrounding text, document/section/page, teachingMode, language, preferences hooks }` sent to the action dispatcher interface (implemented in Part 5.1); until then a stub routes to the slice chat.
- T4.5.3 Result presentation surfaces (bottom sheet / side panel) with streaming, citations, "save to notebook".
Tests: toolbar appears on selection in all content types; request payload correctness.
Accept: each action produces a correctly shaped request.

### PART 4.6 - Notebook management
Master: Stage 4 Part 4.6, section 13.6 | Depends: 4.2 | Human gate: none
Tasks:
- T4.6.1 Entities: Notebook, NotebookPage (templates: blank, lined, grid), folders, links to documents/pages/annotations.
- T4.6.2 Page elements: text blocks, images, stroke layers (Part 4.7), diagram attachments (Stage 9), AI-note blocks clearly labelled as AI-generated and separate from student writing.
- T4.6.3 Autosave (debounced + on pause/stop), crash recovery (write-ahead journal), versioned snapshots of pages.
- T4.6.4 Notebook search (text blocks now, recognized handwriting later), export (PDF image export; structured export).
Tests: kill app mid-edit -> recover last state; large notebook performance.
Accept: no data loss in kill-testing; AI content separated from original notes.

### PART 4.7 - Stylus canvas
Master: Stage 4 Part 4.7, sections 9.1-9.3 | Depends: 4.6 | Human gate: HG-DEVICE (stylus tablet)
Tasks:
- T4.7.1 Low-latency drawing surface (use platform low-latency ink APIs where available; decide in ADR), pen/eraser (stroke and partial)/selection (lasso)/highlighter, undo/redo, palm rejection, pressure, tilt, timestamps.
- T4.7.2 Stroke storage format (versioned, compact binary or JSON-lines: points with x,y,pressure,time,tilt, pen attributes, stroke order, page transform) stored as files per page with DB index; original strokes immutable once committed except by explicit user edit.
- T4.7.3 Page navigation, zoom/pan with stylus vs touch distinction, infinite/fixed page sizes.
- T4.7.4 Text, image and ink on the same page; hit-testing for selection regions (word/line/region/page selection groundwork for Stage 8).
- T4.7.5 Export strokes (SVG/PNG/PDF) and round-trip fidelity test.
Tests: stroke fidelity (write -> store -> reload identical); undo/redo property tests; latency measurement on device.
Accept: natural writing feel on a real stylus tablet; strokes preserved exactly. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 4.8 - Split-screen study
Master: Stage 4 Part 4.8, section 13 | Depends: 4.5, 4.7 | Human gate: HG-DEVICE
Tasks:
- T4.8.1 Layouts: reader + AI panel, reader + notebook, reader + diagram panel (placeholder), notebook + AI; resizable divider; portrait fallbacks; Android system split-screen/multi-window and foldable posture handling.
- T4.8.2 State retention across rotation/multi-window; drag selected text into notebook; copy AI answer to notebook as labelled AI block.
- T4.8.3 Window-size-class driven adaptive navigation (rail on tablets).
Tests: configuration-change tests; screenshot tests of layouts.
Accept: useful layouts on tablet sizes; no state loss on resize. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 4.9 - Navigation and accessibility
Master: Stage 4 Part 4.9, sections 1A.4, 7.5 | Depends: 4.1-4.8 | Human gate: HG-EXPERT (accessibility review optional)
Tasks:
- T4.9.1 Keyboard navigation and shortcuts; focus order and visible focus; TalkBack content descriptions and custom actions for reader/annotations where feasible; text scaling to 200%; high-contrast theme; reduced motion.
- T4.9.2 Learning-difference supports (13A): dyslexia-friendly font option, line spacing/letter spacing controls, reduced-clutter mode, text-to-speech with word highlighting hooks (engine in Stage 9), short-session pacing options; configurable not diagnostic.
- T4.9.3 Accessibility test checklist `docs/accessibility/CHECKLIST.md`; automated checks (Compose accessibility tests, Lint).
Accept: checklist passes; supports available in settings.

### PART 4.10 - Offline workspace test
Master: Stage 4 Part 4.10, sections 15.4, 17A.1 | Depends: 4.1-4.9 | Human gate: HG-DEVICE, HG-STUDENTS
Tasks:
- T4.10.1 Airplane-mode scripts: import, open, read, annotate, write, save, search, navigate, restart; run on each available device; record.
- T4.10.2 Usability test round 2 with students (kit reuse); triage and fix.
- T4.10.3 Performance and data-integrity pass (kill tests, storage-full, rotate, background).
Accept: all workspace flows pass offline; issues triaged.

### STAGE 4 GATE
Deliverables: functional tablet workspace, reader and library, notebook + stylus, contextual toolbar, split-screen.
Checkpoint (master): a student can import a book, read, highlight, write notes and organize study material offline, with no AI required for basic workspace operations; usability test completed.

===========================================================================
# STAGE 5 - CONTEXTUAL AI TUTOR AND BUILT-IN TEACHING ENGINE
===========================================================================
Purpose: a tutor that teaches (hints, questions, explanations, diagnosis) from the student's own material, using built-in versioned teaching knowledge and relevant stored context, fully offline.

### PART 5.1 - Central AI action dispatcher
Master: Stage 5 Part 5.1, sections 7, 7.1 | Depends: 4.5, 3.9 | Human gate: none
Tasks:
- T5.1.1 `ActionDispatcher` (domain): input `ActionRequest` (plan 4.5.2) + session; output a stream of typed results (text chunks, citations, structured side outputs, follow-up suggestions). Actions: Explain, Expand, Shorten, AskAI, Test (hands off to Stage 7 service), Visualize (hands off to Stage 9 service), PracticeQuestion, CheckWork (handwriting, Stage 8), Summarize.
- T5.1.2 Build the context package: selection + surrounding text + document/section/page + retrieved passages (3.7/3.8) + memory slots (5.9) + teaching mode + language + preferences. Never send whole books unless the task is explicitly broad (chapter/book summary uses map-reduce over sections with citations).
- T5.1.3 Request lifecycle: cancel, retry, regenerate-with-different-depth; request tracing (content-free) for evaluation.
- T5.1.4 Plug-in registry so later stages register new actions without editing the dispatcher core.
Tests: payload contracts per action; broad-task path uses staged summarization; cancellation.
Accept: every toolbar action reaches a workflow with correct context.
Slice findings (D-035): "summarise this document" was refused; it needs the broad-task path.

### PART 5.2 - Teaching policy engine
Master: Stage 5 Part 5.2, sections 6.3, 6.4 | Depends: 5.1, 1.9 | Human gate: none
Tasks:
- T5.2.1 Task classifier (rules first; small-model assist validated by schema): question types (factual doubt, concept explanation, problem solving, procedure, misconception, exam help, revision, meta-learning).
- T5.2.2 `PolicyEngine` producing a validated `PolicyDecision` (plan 8.4) from task, mode, student evidence, session state; deterministic rules make the important decisions (hint level progression, direct-answer override, mode constraints); the LLM may only fill descriptive fields and is schema-validated with fallback to rule defaults.
- T5.2.3 Teaching modes as data: Learn With Me (hint-first), Explain Clearly (direct + check), Practice (hints, avoids early reveal), Exam Practice (controlled assistance with visible rules), Quick Answer (concise), Deep Dive (derivations, limitations). Mode switch anytime; explicit "just explain" overrides hint-first.
- T5.2.4 Safety gate before policy: distress/self-harm and sensitive-content routing (Part 5.7 content), injection-aware input handling.
- T5.2.5 Policy trace (reason_for_strategy) stored with the interaction for evaluation and for the UI "why this response?" panel.
Tests: table-driven rules; property: Quick Answer/explicit request never withheld; Practice mode never reveals the final answer before the configured hint level.
Accept: policy decisions deterministic where specified, validated everywhere, traceable.

### PART 5.3 - Explain
Master: Stage 5 Part 5.3, section 7.2, 6.7 | Depends: 5.2 | Human gate: none
Tasks:
- T5.3.1 Prompt templates `explain@v1` with depth (beginner/intermediate/advanced/exam/revision) driven by PolicyDecision; define terms; examples and analogies; link prerequisites (retrieved) and earlier concepts; cite sources; separate source wording from AI explanation.
- T5.3.2 Optional check-for-understanding question appended when the policy says so (one question at a time).
- T5.3.3 Level estimation from demonstrated performance, explicit selection and feedback only (never age/appearance).
- T5.3.4 Language handling per language scope (response language = student preference, source language preserved in quotes).
Tests: strategy-selection and groundedness datasets; human-reviewed samples.
Accept: Explain meets groundedness and helpfulness criteria on the dataset.

### PART 5.4 - Expand and Shorten
Master: Stage 5 Part 5.4, sections 7.3, 7.4 | Depends: 5.2 | Human gate: none
Tasks:
- T5.4.1 Expand: add missing intermediate reasoning, define terms, add examples; preserve meaning; label all additions as AI-added; keep original text visibly separate.
- T5.4.2 Shorten: preserve essential meaning, conditions, exceptions, formulas and technical terms; offer bullet vs concise paragraph; never drop a qualifier that changes the claim.
- T5.4.3 Verification pass: automatic check that key conditions/numbers/terms from the source appear in the shortened output (term/number preservation check) and that the expansion does not contradict the source.
Tests: dataset of passages with must-keep facts; fidelity metrics.
Accept: fidelity check passes at target; failures fall back to a safer, more literal output.

### PART 5.5 - Hint ladder and guided solving
Master: Stage 5 Part 5.5, sections 6.5, 6.6, 6.9 | Depends: 5.2 | Human gate: HG-EXPERT (educator review of ladder behaviour)
Tasks:
- T5.5.1 Hint-ladder state machine levels 1-6 (understand question; recall concept; strategic hint; partial step; guided solution; full worked solution) stored per problem attempt (`StudentAttempt`).
- T5.5.2 Rules: one useful question at a time; do not repeat an unhelpful hint; diagnose why the student is stuck and change strategy; never withhold the full solution when explicitly requested; apply configured assistance policy in Practice/Exam modes.
- T5.5.3 Level-appropriate prompts per level; the model must not exceed the allowed reveal level (verification pass checks the output does not contain the final answer/steps beyond the level; if it does, regenerate or replace with the safe template).
- T5.5.4 Worked-example and fading workflow (full example -> varied second -> partially completed -> independent -> transfer), skipped for demonstrated competence.
- T5.5.5 After a solution, offer a similar independent practice question.
- T5.5.6 Socratic questioning moderation: simple factual doubts answered directly; Socratic only when helpful.
Tests: hint-ladder dataset (scenarios with expected maximum reveal); leak detector tests.
Accept: ladder never leaks beyond level; student can always escalate.

### PART 5.6 - Misconception diagnosis
Master: Stage 5 Part 5.6, section 6.8 | Depends: 5.5 | Human gate: HG-EXPERT
Tasks:
- T5.6.1 Error taxonomy (arithmetic, terminology, missing prerequisite, wrong formula, false assumption, logic, incomplete explanation) and per-subject extensions (hooks for Stage 6).
- T5.6.2 Diagnosis workflow: locate incorrect statement/step -> classify -> ask a diagnostic question if unclear -> explain via contrast/counterexample -> student corrects -> similar-but-not-identical question -> independent check -> record evidence.
- T5.6.3 Structured output `MisconceptionFinding { location, type, confidence, evidence, suggestedQuestion }` schema-validated; low confidence triggers a clarification question instead of asserting.
- T5.6.4 Misconception records (Misconception entity) written through the memory pipeline (Part 5.9/10.4) as observed/inferred with provenance.
Tests: misconception dataset; false-diagnosis rate; human review.
Accept: diagnosis measured against human labels; uncertain cases ask, not assert.

### PART 5.7 - Contextual conversation, safety and over-reliance behaviour
Master: Stage 5 Part 5.7, sections 14A.2, 14A.3, 6.11, 6.12 | Depends: 5.1, 2.5 | Human gate: HG-EXPERT (safety review)
Tasks:
- T5.7.1 Follow-up handling with bounded context + rolling summary; reference resolution ("that step", "the previous formula") using session state, not entire transcripts.
- T5.7.2 `core/safety`: local rule layer + model classification for distress/self-harm, harassment, inappropriate requests; responses use a static crisis-help message asset (region-neutral by default, local numbers can be added later); do not over-refuse legitimate educational content (history, biology, literature); works offline.
- T5.7.3 Over-reliance behaviours: encourage an attempt first in guided modes while honouring the student's choice of direct answers; honest uncertainty statements; no engagement-maximizing nudges or streak pressure.
- T5.7.4 Feedback rules enforced in grading/feedback templates: refer to the student's actual answer; what is right; what is wrong/missing; why; concrete next step; chance to apply.
- T5.7.5 Metacognitive prompts (goal setting, prediction, monitoring, reflection) used sparingly at useful moments.
- T5.7.6 Safety evaluation dataset run (distress, sensitive-educational, injection); thresholds as acceptance.
Tests: safety dataset; injection documents; repeated-request behaviour.
Accept: safety behaviours pass dataset and expert review.
Slice findings (D-035): "explain that more simply" was refused; follow-ups need the previous turns.

### PART 5.8 - Built-in teaching strategy library
Master: Stage 5 Part 5.8, sections 6.1-6.2 | Depends: 1.9 | Human gate: HG-EXPERT (educator approval of each strategy)
Tasks:
- T5.8.1 Finalize strategy schema and loader (`teaching-library/`), versioned, validated at build time; strategies are data, loaded by id@version.
- T5.8.2 Author approved strategies (target: all research areas from 1.9, each with objective, task types, conditions, required context, procedure, example language, when-not-to-use, expected response, evaluation method, references, limitations).
- T5.8.3 Link strategies to the policy engine's selection rules and to the evaluation dataset (strategy-selection scenarios from 1.9 plus new ones).
- T5.8.4 Strategy outcome tracking hooks (`TeachingStrategyOutcome`) written after interactions (observations, not causal claims).
- T5.8.5 Release process: any strategy change -> version bump -> regression run -> optional teacher sign-off recorded; the running AI cannot modify the library.
- T5.8.6 Model tuning (optional, measured): compare the chosen local model with rules and prompts only against the same model with a lightweight fine-tune (for example LoRA adapters, if the runtime supports them; verify at the time) trained on original or openly licensed teaching examples. Adopt tuning only if it beats the rules-only baseline on the explanation, hint-ladder and grounding datasets and still runs on-device within the tier budgets. Training data and adapters are versioned and recorded in the licence inventory. Never train from scratch.
Tests: schema validation, loader tests, strategy-selection dataset.
Accept: library versioned and traceable; selection accuracy measured.

### PART 5.9 - Preference and session memory retrieval
Master: Stage 5 Part 5.9, sections 4.1, 4.4-4.7 | Depends: 2.5, 5.2 | Human gate: none
Tasks:
- T5.9.1 `core/memory` foundation: MemoryRecord store with provenance (explicit/observed/inferred), confidence, supersession, user-editable flag; DAOs and migrations.
- T5.9.2 Memory write pipeline (10 steps from master 4.4): identify -> classify -> explicit/observed/inferred -> dedup -> compare -> append/update/qualify/contradict -> provenance -> confidence -> transactional commit -> async index update. Only meaningful interactions create long-term memory; greetings/one-offs/guesses do not.
- T5.9.3 Tier-A guard: no preference or learning memory is written from a single unchecked model output; require explicit user statements, rule-based extraction, or user confirmation prompts ("Remember that you prefer hints first?").
- T5.9.4 Memory retrieval pipeline (master 4.5): classify request -> session summary -> relevant preferences -> relevant mastery/mistakes -> document passages -> rank/filter -> compact labelled package; irrelevant memories are excluded.
- T5.9.5 Basic memory inspector UI (list, edit, delete) to prove user control early; full screens in Stage 10.
Tests: dedup/contradiction handling; relevance filtering (no unrelated memory in prompts); provenance completeness.
Accept: relevant preferences and session state reach prompts; noisy memory is not created.

### PART 5.10 - Evaluate tutor quality and tester trial
Master: Stage 5 Part 5.10, sections 6.13, 17A.2 | Depends: 5.1-5.9 | Human gate: HG-STUDENTS (informal testers)
Tasks:
- T5.10.1 Build the tutor evaluation suite: correctness, helpfulness, hint quality, directness, source grounding, misconception handling; automated judges only as assistants; human-reviewed samples.
- T5.10.2 Regression datasets for strategy selection, hint ladder, misconception diagnosis wired into `tools/eval`.
- T5.10.3 Tester trial design: a few testers (owner and friends) study real material for about a week, some with the guided tutor and some with Quick Answer; write the success criteria BEFORE running; record what helped, what confused, and what they asked for.
- T5.10.4 Run the trial, report honestly including negative results, and record the decision in DECISION_LOG.md.
- T5.10.5 Feed findings into the teaching library only via versioned releases.
Accept: tutor suite baseline stored; tester trial completed (or gate logged) and written up. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### STAGE 5 GATE
Deliverables: contextual tutor, teaching policy, hint-first guided solving, Explain/Expand/Shorten, memory retrieval, evaluation suite, pilot results.
Checkpoint (master): the AI answers about selected material, guides through a problem, gives a direct explanation on request, identifies a misconception and uses relevant stored context offline.

===========================================================================
# STAGE 6 - VERIFIED REASONING AND SUBJECT-SPECIFIC TEACHING
===========================================================================
Purpose: make quantitative and subject-specific tutoring trustworthy: the model proposes, deterministic tools verify. (Master: Stage 5.5.)

Slice findings (D-035): a calculation with the student's own numbers was withheld as unverifiable; until verified maths exists, say why.

### PART 6.1 - Subject families for the launch segment
Master: Stage 5.5 Part 5.5.1, section 6A.1 | Depends: 5.10, 1.1 | Human gate: HG-OWNER (confirm launch subjects), HG-EXPERT (subject teacher)
Tasks:
- T6.1.1 For each launch subject family (default launch subjects: mathematics, physics, chemistry; any other family only if the owner adds it in Part 1.1) write `docs/subjects/<family>.md`: notation, typical question types, typical misconceptions, verification method, hint-ladder variations, test formats, source-document features.
- T6.1.2 Mark which families need full verified reasoning at launch vs best-effort; only build modules (6.8) for launch-scope families.
- T6.1.3 Extend the misconception taxonomy and teaching strategies per family.
Accept: per-family specs reviewed by a subject teacher.

### PART 6.2 - Offline verification engine
Master: Stage 5.5 Part 5.5.2, section 6A.2 | Depends: 0.5 (SPIKE-D), 6.1 | Human gate: HG-DEVICE
Tasks:
- T6.2.1 Select and integrate the offline symbolic/numeric engine (decision from SPIKE-D and 1.7) behind `core/verification` interface `VerificationEngine { solve, simplify, evaluate, equivalent, differentiate/integrate/limit (as needed), matrix ops, statistics, plot data }`.
- T6.2.2 Check licence, size, startup time, memory; run on all device tiers; sandbox with timeouts and memory limits; graceful failure.
- T6.2.3 Engine unit tests on the verified-math dataset (correctness vs known answers).
- T6.2.4 Version it in `versions.json`.
Accept: engine correct on the dataset within latency budget on the mid tablet. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 6.3 - Tool-call interface
Master: Stage 5.5 Part 5.5.3 | Depends: 6.2, 2.7 | Human gate: none
Tasks:
- T6.3.1 Tool schema (plan 8.6) with strict validation of model-emitted requests (reject unknown tools/args, bound sizes).
- T6.3.2 Execute in a bounded sandbox (time, memory, no file/network access); return `ToolResult` to the model for a second pass; maximum tool-call depth per turn.
- T6.3.3 Prompt scaffolding for tool use that works with small models (few-shot, constrained decoding where available); fallback when tool-calling is unreliable: application code extracts expressions with parsers and calls the engine directly.
- T6.3.4 Untrusted-input handling for tool arguments (document text can't trigger tools by itself).
Tests: malformed tool calls; adversarial prompts; timeout behaviour.
Accept: tool loop reliable at the Q4 threshold.

### PART 6.4 - Step checker
Master: Stage 5.5 Part 5.5.4 | Depends: 6.2 | Human gate: HG-EXPERT
Tasks:
- T6.4.1 Parse a student's written solution into steps (typed input first; handwriting integration in Part 8.9); normalize expressions.
- T6.4.2 Check equivalence between consecutive steps (algebraic/numeric equivalence, domain restrictions); locate the first wrong step; classify the likely error (sign, distribution, arithmetic slip, wrong formula, invalid cancellation).
- T6.4.3 Handle valid alternative methods and ambiguous notation by asking for clarification.
- T6.4.4 Evaluate on the step-error dataset (Q5).
Accept: localization accuracy >= target with human spot review.

### PART 6.5 - Units and quantities
Master: Stage 5.5 Part 5.5.5 | Depends: 6.2 | Human gate: none
Tasks:
- T6.5.1 Unit system, dimensional analysis, conversions, significant figures/rounding rules by subject convention, physical constants table with sources.
- T6.5.2 Quantity-aware checks in the step checker and in answer evaluation (right number, wrong unit; correct sig figs).
- T6.5.3 Educational messaging for dimension mismatch.
Tests: unit conversion property tests; dimensional-analysis cases.
Accept: unit errors detected and explained.

### PART 6.6 - Math rendering and extraction
Master: Stage 5.5 Part 5.5.6, section 6A.3 | Depends: 3.2, 4.3 | Human gate: HG-DEVICE
Tasks:
- T6.6.1 Decide renderer (KaTeX/MathJax in bundled offline WebView vs native) by measurement; implement equation rendering in reader overlays, chat, tests, diagrams, exports.
- T6.6.2 Structured equation representation (LaTeX-like or MathML-like) stored with formula blocks; copyable equations; accessible math output for TalkBack.
- T6.6.3 Connect formula-aware extraction to the Stage 3 parser (math OCR where chosen); verify extracted formulas by re-render comparison on the seed equation-heavy PDF.
- T6.6.4 Update chunker to keep formulas with their explanations (re-run Part 3.10 evaluation; no regression).
Accept: equations render offline and extracted formulas are mostly correct per measured rate.

### PART 6.7 - Integrate verification with the tutor
Master: Stage 5.5 Part 5.5.7 | Depends: 6.3, 6.4, 5.5, 5.6 | Human gate: none
Tasks:
- T6.7.1 Verified/unverified labels on numeric and symbolic claims in tutor output; UI badge explaining "checked by calculation".
- T6.7.2 Model-tool disagreement handling: trust the tool, re-explain, log the case (content-free) for evaluation.
- T6.7.3 Hint ladder + misconception diagnosis use step-checker output to give targeted hints at the exact wrong step.
- T6.7.4 Pre-answer verification: the tutor's own worked solutions are verified before being shown; unverifiable solutions are labelled or withheld per policy.
Tests: disagreement scenarios; leakage checks remain intact.
Accept: no unverified numeric answer is presented as verified.

### PART 6.8 - Optional subject modules
Master: Stage 5.5 Part 5.5.8, sections 6A.4-6A.6 | Depends: 6.1, 6.3 | Human gate: HG-OWNER (confirm which modules are in launch scope)
Tasks (build only modules in launch scope):
- T6.8.1 (NOT built by default; only if the owner adds programming) Programming: restricted local code execution sandbox (time/memory limits, no network/file access), test-case runner, error explanation, syntax highlighting.
- T6.8.2 (NOT built by default; only if the owner adds languages) Language learning: vocabulary/grammar practice workflows, pronunciation feedback hooks to Stage 9 voice, spaced vocabulary review hooks to Stage 10.
- T6.8.3 Science notation: chemical formula/equation parsing, balancing check, unit conversion, physics diagram helpers.
Accept: each built module passes its dataset; excluded modules are documented as out of scope.

### PART 6.9 - Subject-specific strategies and datasets
Master: Stage 5.5 Part 5.5.9, section 6A.7 | Depends: 6.1, 5.8 | Human gate: HG-EXPERT
Tasks:
- T6.9.1 Add subject-specific teaching strategies and explainer rules to the library (versioned, reviewed), researched online from credible sources (URLs and dates recorded, own wording).
- T6.9.2 Build per-subject datasets (verified answers, step errors, misconceptions, tests) in `datasets/`.
- T6.9.3 Wire into `tools/eval` with thresholds.
Accept: datasets versioned and reviewed.

### PART 6.10 - Evaluate verified reasoning
Master: Stage 5.5 Part 5.5.10 | Depends: 6.1-6.9 | Human gate: HG-EXPERT
Tasks:
- T6.10.1 Measure verified-answer accuracy, false-verification rate, step-error localization, tutor correctness on quantitative problems, tool-loop reliability.
- T6.10.2 Human review of a sample; compare model-only vs model+tools accuracy to quantify the benefit.
- T6.10.3 Publish `docs/eval-results/stage6/REPORT.md`; fix gaps or log limitations.
Accept: Q5 met or limitations explicitly accepted by the owner.

### STAGE 6 GATE
Deliverables: offline verification engine and tool interface, step checker, math rendering, subject strategies/datasets, verified-reasoning evaluation report.
Checkpoint (master): the tutor never presents an unverified numeric or symbolic answer as verified, detects model-tool disagreements, and localizes wrong steps at the set thresholds.
Milestone 1 (Stages 0-6) review: local learning prototype complete (tablet workspace, local model, offline retrieval, grounded explanations, teaching policy, hint-first solving, basic memory, verified answers, pilot results). Record in PROJECT_LOG.md.

===========================================================================
# STAGE 7 - TEST GENERATION, ANSWER EVALUATION AND TESTBOOK
===========================================================================
Purpose: tests from the student's material, rubric-based grading with feedback, and a persistent, inspectable Testbook. (Master: Stage 6.)

### PART 7.1 - Test configuration
Master: Stage 6 Part 6.1, sections 8.1-8.3 | Depends: 5.1, 3.7 | Human gate: none
Tasks:
- T7.1.1 `TestConfig { sources(scope/chapters/pages/selection), questionCount, types[], difficultyRange/progression, mode(learn/practice/exam/past-paper), timeLimit?, language }`; UI to build it; presets (quick quiz, chapter test, exam practice).
- T7.1.2 Source resolution into retrievable evidence sets with coverage checking (ensure questions span the selected content, not one passage).
- T7.1.3 Entities: Test, TestQuestion, TestAnswer, TestEvaluation (Room + migrations).
- T7.1.4 (13A) Past-paper mode setup: import exam papers and mark schemes as document types; timed sessions; mapping to syllabus items where available.
Accept: configuration produces a valid generation request.

### PART 7.2 - MCQ generation
Master: Stage 6 Part 6.2 | Depends: 7.1, 2.7 | Human gate: HG-EXPERT (sample review)
Tasks:
- T7.2.1 Prompt + schema for MCQs (stem, options, correct index, per-option rationale, source refs); distractors based on listed common misconceptions.
- T7.2.2 Validation pass: exactly one correct option unless explicitly designed otherwise (independent answering pass by the model with the source, plus rule checks: no duplicate options, no "all of the above" misuse, option length bias check, answer position shuffled deterministically).
- T7.2.3 For quantitative MCQs verify the key using the verification engine (Stage 6).
- T7.2.4 Source-reference check (question supported by cited passage).
Tests: question-generation dataset; ambiguity rate via independent solver agreement.
Accept: ambiguity/invalid-key rate under threshold on human-reviewed sample.

### PART 7.3 - Short-answer generation
Master: Stage 6 Part 6.3 | Depends: 7.1 | Human gate: none
Tasks:
- T7.3.1 Definition, explanation, relationship and true/false-with-justification questions with expected concepts and accepted alternative wording.
- T7.3.2 Rubric stub (points, marks, evidence hints) generated and schema-validated.
- T7.3.3 Do not test details absent from the selected content unless labelled prerequisite/application.
Accept: questions tied to sources with rubrics.

### PART 7.4 - Comprehensive questions
Master: Stage 6 Part 6.4 | Depends: 7.3 | Human gate: HG-EXPERT
Tasks:
- T7.4.1 Long-answer, compare/contrast, step-by-step problem-solving, diagram-labelling prompts with structured rubrics (required points, optional points, common errors, partial-credit rules).
- T7.4.2 Hidden answer key stored separately; never displayed before submission unless the student chooses reveal.
- T7.4.3 Human-review tool for rubrics (export for educator).
Accept: rubrics validated by an educator on a sample.

### PART 7.5 - Application and scenario questions
Master: Stage 6 Part 6.5 | Depends: 7.3, 6.7 | Human gate: HG-EXPERT
Tasks:
- T7.5.1 Scenario/transfer questions in a new but fair context; mark extension knowledge (`isExtension=true`) and show the label to students.
- T7.5.2 Fairness check: all needed concepts appear in the source or are labelled prerequisites.
Accept: transfer questions labelled and fair.

### PART 7.6 - Progressive difficulty
Master: Stage 6 Part 6.6, section 8.2 | Depends: 7.2-7.5 | Human gate: none
Tasks:
- T7.6.1 Difficulty model across six levels (recall, understanding, application, analysis, evaluation, transfer) plus prerequisites and reasoning-step count; not a single score.
- T7.6.2 Adjust difficulty from demonstrated performance (evidence from Stage 10 later; use session performance now).
- T7.6.3 Sequencing within a test (easy to hard or interleaved per mode).
Accept: generated sets match requested difficulty profile.

### PART 7.7 - Answer submission
Master: Stage 6 Part 6.7 | Depends: 7.1 | Human gate: HG-DEVICE
Tasks:
- T7.7.1 Typed answers first (with equation input helper); autosave drafts; timers for exam mode; offline guaranteed.
- T7.7.2 Integrate selected handwriting regions (after Stage 8 recognition) and voice answers (after Stage 9) through the same `AnswerInput` interface; show recognized text for confirmation.
- T7.7.3 Reveal-answer rules and assistance policy per mode (visible, user-controlled).
- T7.7.4 Exam-mode integrity tracking: in Exam Practice mode, detect and record integrity flags during a test (app leaves the foreground, split-screen or multi-window opened, screenshots/screen recording blocked where the platform allows, large pasted text, AI/help actions attempted). Flags are saved with the attempt and shown on the result; the app does not claim perfect cheating detection and cannot see other apps (verify what Android allows). Works offline.
Accept: answers stored with timing and help-used metadata.

### PART 7.8 - Rubric-based answer evaluation
Master: Stage 6 Part 6.8, sections 8.4, 8.7 | Depends: 7.4, 6.4 | Human gate: HG-EXPERT
Tasks:
- T7.8.1 Evaluator producing `TestEvaluation { perPoint[ {point, awarded, evidenceQuote} ], incorrectClaims, missingConcepts, contradictions, reasoningFlaws, calculationErrors, terminologyIssues, clarity, marks, confidence, feedback }` with schema validation and bounded retries.
- T7.8.2 Semantic matching: allow correct alternative wording; not keyword matching; evidence quoting from the student's answer for every awarded/denied point.
- T7.8.3 Conservative scoring when confidence is low: flag for review, offer "ask me to clarify", or request re-evaluation instead of guessing; never give full marks on unverifiable claims.
- T7.8.4 Quantitative answers graded with the step checker and units (Stage 6); partial credit for correct method with arithmetic slip per rubric.
- T7.8.5 Feedback generation follows feedback rules (5.7.4) and misconception diagnosis hooks.
- T7.8.6 Result view leads with everything the student got wrong and everything they missed (each with evidence from their answer and the source passage), not with a marks table. Numeric marks stay available but secondary and can be hidden. All of it is saved to the Testbook.
Tests: grading dataset (varied-correct, partial, misconception, correct-number wrong-reasoning, right-reasoning minor slip, ambiguous, long missing-concept).
Accept: agreement with humans at Q9 thresholds or limitations logged.

### PART 7.9 - Testbook persistence
Master: Stage 6 Part 6.9, sections 8.5, 8.6 | Depends: 7.8 | Human gate: none
Tasks:
- T7.9.1 Persist tests, questions, source refs, answers, evaluations, marks, mistake categories, related concepts, recommended revision, reattempt history locally.
- T7.9.2 Testbook UI: saved tests, attempt history, question-by-question feedback, mistake categories, reattempt (same/regenerated variants), filters.
- T7.9.3 Write evidence into learning memory (Stage 10 contract: `ConceptMasteryEvidence`, `StudentAttempt`, `Misconception`) with provenance and help-used flags.
- T7.9.4 Export/backup of Testbook data; deletion controls.
Tests: migration tests; restore round trip.
Accept: Testbook is persistent, inspectable, and feeds learning evidence.

### PART 7.10 - Evaluate grading reliability
Master: Stage 6 Part 6.10, section 8.7 | Depends: 7.8, 7.9 | Human gate: HG-EXPERT (human-reviewed dataset)
Tasks:
- T7.10.1 Build a human-reviewed answer dataset (all categories in 8.7); reviewed by the owner or a teacher on a sample.
- T7.10.2 Measure agreement, consistency (same answer graded repeatedly), partial-credit behaviour, false marking, uncertainty calibration.
- T7.10.3 Set UI behaviour for low-confidence grades (flag, ask clarification, request human review).
- T7.10.4 Publish `docs/eval-results/stage7/REPORT.md`.
Accept: Q9 met or limitations accepted by the owner; ambiguity is shown, not hidden.

### STAGE 7 GATE
Deliverables: test generator, multiple formats, structured evaluation, persistent Testbook, human-reviewed grading benchmark.
Checkpoint (master): students generate tests from their own material, answer, receive useful feedback, and revisit saved mistakes offline.

===========================================================================
# STAGE 8 - HANDWRITING INTELLIGENCE
===========================================================================
Purpose: natural writing with exact preservation of the original strokes; recognition and AI analysis only on request. (Master: Stage 7.)

### PART 8.1 - Stabilize stylus input and stroke storage
Master: Stage 7 Part 7.1, sections 9.1, 9.3 | Depends: 4.7 | Human gate: HG-DEVICE
Tasks:
- T8.1.1 Harden the Part 4.7 canvas: pressure/tilt/time fidelity on all stylus test devices, palm rejection edge cases, long-session stability, memory with thousands of strokes.
- T8.1.2 Stroke file format v1 frozen and versioned with migration path; checksum per page file; write-ahead journal and autosave; crash/restart recovery tests.
- T8.1.3 Immutable original stroke layer: edits create new versions/operations; "original" always recoverable.
- T8.1.4 Performance targets: ink latency and frame rate measured per device.
Accept: no stroke loss in kill tests; round-trip fidelity exact.

### PART 8.2 - Research local handwriting recognition
Master: Stage 7 Part 7.2 | Depends: 0.5, 1.7 | Human gate: HG-DEVICE, HG-ASSET (handwriting samples from the owner and friends)
Tasks:
- T8.2.1 Collect handwriting samples from the owner and willing friends (print, cursive, mixed, fast/slow, different pens) and label ground truth into `datasets/handwriting/`.
- T8.2.2 Benchmark candidate offline recognizers (platform-provided and open models): CER/WER, latency, size, language support, device tiers.
- T8.2.3 ADR choosing provider(s) behind `HandwritingRecognitionProvider`; plan fallbacks.
Accept: recognition accuracy numbers on real student handwriting recorded. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 8.3 - Text recognition on request
Master: Stage 7 Part 7.3, section 9.2 | Depends: 8.2 | Human gate: HG-DEVICE
Tasks:
- T8.3.1 Recognition orchestration service invoked only by explicit user action (select region -> "Transcribe"), never continuous background analysis; cancel support; memory scheduling with other models.
- T8.3.2 Output: recognized text with word-level confidence, alternates, and uncertain regions flagged; never invent unreadable text (show placeholders).
- T8.3.3 Persist as a separate `RecognizedText` record linked to stroke ids and page (never replaces strokes).
- T8.3.4 Student correction UI for recognized text (edits recorded as corrections, usable as future evaluation data only if the user opts in).
Accept: transcription works offline with confidence shown.

### PART 8.4 - Layout recognition
Master: Stage 7 Part 7.4 | Depends: 8.3 | Human gate: none
Tasks:
- T8.4.1 Segment strokes into lines, paragraphs, columns, labels, margins, math regions and diagram regions; preserve mixed text/diagram relationships.
- T8.4.2 Layout representation (`HandwritingLayout`) with reading order and bounding regions; confidence per segment.
- T8.4.3 Evaluate on mixed-layout samples; handle edge cases (arrows, tables, side notes).
Accept: layout metrics recorded; ambiguous layout asks the student.

### PART 8.5 - Mathematical handwriting recognition
Master: Stage 7 Part 7.5, section 9.4 | Depends: 8.2, 6.2 | Human gate: HG-ASSET (math handwriting samples)
Tasks:
- T8.5.1 Build the dedicated math test set: equations, fractions, superscripts/subscripts, matrices, symbols, integrals, mixed text+math, messy writing.
- T8.5.2 Evaluate offline math recognizers; produce structured expressions (LaTeX-like) with alternatives and confidence.
- T8.5.3 Use the verification engine to validate parse plausibility (e.g. well-formedness, equivalence checks across alternatives) and to ask for confirmation when ambiguous.
- T8.5.4 Never claim perfect recognition; display recognized math for student confirmation before grading/checking.
Accept: measured expression-level accuracy; confirmation step implemented.

### PART 8.6 - Region selection
Master: Stage 7 Part 7.6, section 9.5 | Depends: 4.7, 8.4 | Human gate: HG-DEVICE
Tasks:
- T8.6.1 Selection by word, line, region (lasso/rectangle), page, multiple pages; highlight selected strokes; show selection scope before analysis.
- T8.6.2 Action menu for selection: transcribe, explain, check work, summarize, create practice questions, add to Testbook answer.
- T8.6.3 Selection payload `HandwritingSelection { pages, strokeIds, bounds }` feeds the action dispatcher (Part 5.1).
Accept: all selection scopes work with stylus and touch.

### PART 8.7 - Keep representations separate
Master: Stage 7 Part 7.7, section 9.3 | Depends: 8.3, 8.4 | Human gate: none
Tasks:
- T8.7.1 Three record types with links: `StrokeLayer` (original), `RecognizedText/Layout` (derived, versioned by recognizer), `AiInterpretation` (explanation/check results with prompts/versions and source links).
- T8.7.2 Rules enforced in code and tests: no operation overwrites a lower layer; re-recognition creates a new version; deletion semantics per layer.
- T8.7.3 UI toggles to view each representation; AI interpretation visually distinct from student writing.
Tests: invariants (original stroke checksum unchanged after any recognition/AI action).
Accept: invariants proven by tests.

### PART 8.8 - On-request analysis
Master: Stage 7 Part 7.8, section 9.2 | Depends: 8.6, 8.7, 5.1 | Human gate: none
Tasks:
- T8.8.1 Actions: Transcribe, Explain, Check work, Summarize, Create practice questions; each shows what will be analysed and requires a tap; no background analysis by default (a setting can enable defined workflows with clear UI).
- T8.8.2 Explain/Summarize/Practice flow reuses tutor workflows with the recognized text as UntrustedText.
- T8.8.3 Progress and cancellation for heavy analysis; battery/thermal aware.
Accept: all actions work offline; none starts without user intent.

### PART 8.9 - Handwritten solution checking
Master: Stage 7 Part 7.9, section 9.6 | Depends: 8.5, 6.4, 5.5 | Human gate: HG-EXPERT
Tasks:
- T8.9.1 Pipeline: recognize steps -> ask student to confirm uncertain parts -> reconstruct math/logic steps -> verify each step (step checker) -> locate first error -> teaching-policy response (hint first in guided modes; correction on request).
- T8.9.2 Preserve and show the original image/strokes next to recognized steps; highlight the step in question on the original handwriting.
- T8.9.3 Handle non-math logical solutions (chemistry steps, proofs, derivations) with best-effort checks and explicit uncertainty.
Tests: handwritten-solution dataset (correct, wrong step, ambiguous writing).
Accept: step-level checking works with confirmation of uncertain recognition.

### PART 8.10 - Validate recognition quality
Master: Stage 7 Part 7.10 | Depends: 8.1-8.9 | Human gate: HG-DEVICE, HG-STUDENTS
Tasks:
- T8.10.1 Test varied handwriting styles, speeds, layouts, equations and noisy input on all device tiers; record CER/WER, latency, battery.
- T8.10.2 Verify uncertainty display instead of fabricated text; verify originals unchanged.
- T8.10.3 Publish `docs/eval-results/stage8/REPORT.md` and set the feature-matrix cell for handwriting per tier.
Accept: Q10 measured; limitations documented per tier. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### STAGE 8 GATE
Deliverables: stable canvas, on-request recognition, separate original/recognized/interpreted artifacts, handwritten solution checking, recognition benchmark.
Checkpoint (master): the student can write naturally, select handwriting for analysis and keep the original writing unchanged even when recognition is imperfect.

===========================================================================
# STAGE 9 - VISUAL LEARNING AND VOICE INTELLIGENCE
===========================================================================
Purpose: editable source-linked diagrams and local voice interaction. (Master: Stage 8.)

### PART 9.1 - Concept and relationship extraction
Master: Stage 8 Part 8.1, sections 7.7, 10 | Depends: 3.8, 5.1 | Human gate: HG-EXPERT (relationship correctness sample)
Tasks:
- T9.1.1 Extraction pipeline from retrieved passages: entities, definitions, prerequisites, relationships (is-a, part-of, causes, precedes, compares, depends-on) with confidence and source refs; schema-validated; map-reduce for long sections.
- T9.1.2 Provenance: each relation labelled `source` (explicitly stated) or `ai_inference`; causal edges require explicit textual evidence.
- T9.1.3 Link entities to the concept graph (Stage 10 contract: `Concept` ids).
Accept: extraction measured on a labelled sample (precision/recall of relations).

### PART 9.2 - Structured diagram schema
Master: Stage 8 Part 8.2, section 10.3 | Depends: 1.10 | Human gate: none
Tasks:
- T9.2.1 Finalize `Diagram` schema (plan 8.7) with JSON Schema and Kotlin types; versioned; per node/edge: id, label, type, parent/child or relationship, direction, source passage ids, optional explanation, layout hints.
- T9.2.2 Validator: required fields, id uniqueness, dangling edges, cycles where disallowed, direction semantics per diagram type, label length for tablet legibility, source ref existence.
- T9.2.3 Generation prompt + `StructuredGenerator` integration with retries/fallback (fallback = simpler rule-based tree from section hierarchy).
- T9.2.4 Accuracy checks: relationships supported by source or labelled AI inference; no causation implied from correlation; key concepts not omitted (coverage check vs extracted entities); arrows meaningful.
Tests: diagram dataset; validator property tests.
Accept: invalid diagrams never reach the renderer; fallback exists.

### PART 9.3 - Mind maps and concept maps
Master: Stage 8 Part 8.3, section 10.1 | Depends: 9.2 | Human gate: HG-DEVICE
Tasks:
- T9.3.1 Native Compose renderer: node shapes, edge routing, labels, zoom/pan, readable text sizes on tablets, dark mode, accessibility (node list view for TalkBack).
- T9.3.2 Layout algorithms (radial tree for mind maps, force-directed/layered for concept maps) with deterministic seeds; layout hints respected; incremental relayout on edits.
- T9.3.3 Node-to-source links open the reader at the passage.
- T9.3.4 Save to notebook as an attachment (separate from student writing); export PNG/PDF and structured JSON.
Accept: editable, source-linked maps render smoothly on mid-tier. [D-010: device/tester portion deferred to the Device Validation Round (Part 11.1) and queued; verify on host/emulator now.]

### PART 9.4 - Flowcharts and process diagrams
Master: Stage 8 Part 8.4 | Depends: 9.3 | Human gate: none
Tasks:
- T9.4.1 Ordered steps, decisions, branches, merges, start/end nodes, swimlanes optional; layered layout with orthogonal edge routing.
- T9.4.2 Validation: reachable end states, labelled decision edges, no dead ends unless declared.
- T9.4.3 Timelines and step-by-step solution diagrams as variants.
Accept: process diagrams validated and rendered.

### PART 9.5 - Cause-and-effect and comparison diagrams
Master: Stage 8 Part 8.5, section 10.5 | Depends: 9.2, 9.4 | Human gate: HG-EXPERT
Tasks:
- T9.5.1 Relation typing (correlation vs sequence vs causation); evidence required for causal edges (quoted source passage); otherwise rendered as "related" with a visible AI-inference style.
- T9.5.2 Comparison diagrams/tables (side-by-side attributes) with source refs per cell; hierarchies; simple charts/graphs from extracted data (with verification engine for numbers).
- T9.5.3 Accuracy audit tooling (list unsupported edges).
Accept: no unsupported causal edges in evaluation set.

### PART 9.6 - Diagram interaction
Master: Stage 8 Part 8.6, section 10.4 | Depends: 9.3 | Human gate: HG-DEVICE
Tasks:
- T9.6.1 Tap node -> explanation sheet (generated lazily, cited); open source passage; expand/collapse branches; drag nodes (persist layout); edit labels and relationships (student edits recorded as `origin=student`); undo/redo; add/remove nodes.
- T9.6.2 Autosave diagrams; versioning of AI regeneration vs student edits (never overwrite student edits silently).
- T9.6.3 Diagram as input context for later tutor questions.
Accept: all interactions work with stylus and touch; edits persist.

### PART 9.7 - Local speech-to-text
Master: Stage 8 Part 8.7, sections 11.1-11.3 | Depends: 1.7, 2.6 | Human gate: HG-DEVICE
Tasks:
- T9.7.1 `SpeechRecognitionProvider` implementation (offline); microphone permission flow; visible recording state at all times; push-to-talk and tap-to-toggle; no continuous recording.
- T9.7.2 Display recognized text for correction before sending; confidence-based highlighting; edit transcript.
- T9.7.3 Audio retention policy (default: do not store audio; transcripts per retention setting; deletion controls); no audio upload.
- T9.7.4 Memory scheduling: unload/avoid concurrent LLM when STT model is heavy, per feature matrix.
- T9.7.5 Offline test in airplane mode per tier; WER on the speech dataset per language.
Accept: voice question captured and editable offline.

### PART 9.8 - Voice-aware context
Master: Stage 8 Part 8.8, section 11.1 | Depends: 9.7, 5.1 | Human gate: none
Tasks:
- T9.8.1 Combine the recognized question with current selection, session state and retrieved document/memory context; resolve spoken references ("this paragraph", "the last step") using current UI context.
- T9.8.2 Spoken-intent handling: voice commands for navigation vs questions (small, explicit command set).
- T9.8.3 Follow-up conversation in voice with correct session continuity; switch between voice and text mid-conversation.
Accept: spoken question about a selected paragraph returns a context-aware answer.

### PART 9.9 - Local text-to-speech
Master: Stage 8 Part 8.9, sections 11.1-11.2, 1A.4 | Depends: 1.7 | Human gate: HG-DEVICE
Tasks:
- T9.9.1 `SpeechSynthesisProvider` implementation (offline voices); speak/pause/resume/stop/repeat, interrupt-on-user-speech, speed control, voice selection per language.
- T9.9.2 Math/citation-aware speech normalization (read formulas and symbols sensibly; skip raw citation ids; speak "source page 14").
- T9.9.3 Word highlighting sync for accessibility reading mode in the reader.
- T9.9.4 Battery/latency measurement; fallback when a voice for the language is missing (tell the user).
Accept: spoken answers with full controls offline.

### PART 9.10 - Offline visual and voice evaluation
Master: Stage 8 Part 8.10, section 11.4 | Depends: 9.1-9.9 | Human gate: HG-DEVICE, HG-STUDENTS
Tasks:
- T9.10.1 Measure diagram correctness (human review), source-link accuracy, speech WER/latency/battery per tier and language, interruption recovery (phone call, backgrounding, mic lost).
- T9.10.2 Airplane-mode runs of the full spoken Q&A + diagram flow.
- T9.10.3 Publish `docs/eval-results/stage9/REPORT.md`; set feature-matrix cells for voice and diagrams per tier.
Accept: stage checkpoint passes or limitations documented.

### STAGE 9 GATE
Deliverables: editable visual learning system, source-linked diagrams, local voice question workflow, spoken responses, offline multimodal evaluation.
Checkpoint (master): a student can ask a spoken question about a selected paragraph, get a context-aware spoken answer, and generate an editable source-linked diagram.
Milestone 2 (Stages 7-9) review: complete learning toolset. Record in PROJECT_LOG.md.

===========================================================================
# STAGE 10 - ADAPTIVE LEARNING, LONG-TERM MEMORY AND REVISION
===========================================================================
Purpose: durable learning evidence, concept relationships, revision scheduling, personalization and honest analytics. (Master: Stage 9.)

### PART 10.1 - Durable preference memory and memory controls (backup included)
Master: Stage 9 Part 9.1, sections 4.6, 13.8, 14.3, 13A | Depends: 5.9 | Human gate: HG-DEVICE (restore test)
Tasks:
- T10.1.1 Durable preference memory (depth, language, notation, hint-first preference, example/diagram types, accessibility, goals/exam dates only when explicit) with provenance, last-confirmed, supersession, editability; relevance-aware retrieval.
- T10.1.2 Memory & privacy screens: view preferences, learning profile and evidence, document index status; correct, delete, export; clear conversation; clear document; "what stays on this device".
- T10.1.3 `core/backup`: full local backup/restore (database, documents, strokes, notebooks, annotations, memory snapshots, testbook, settings) with manifest (`BackupRecord`), versioning, integrity checks; optional passphrase encryption (keys via Android Keystore / user passphrase KDF); resumable and interruption-safe.
- T10.1.4 Device migration flow (13A): export to file/SD/USB or share target and restore on a new tablet; models re-downloaded or side-loaded per catalogue.
- T10.1.5 Memory JSON snapshots are exports only; assert Room remains the single source of truth (test: restore from JSON never bypasses Room constraints).
Tests: interrupted backup/restore; corrupted backup rejection; round-trip equality of originals (Q11).
Accept: user can inspect, correct, export, delete and restore memory.

### PART 10.2 - Learning profile
Master: Stage 9 Part 9.2, section 4.1B | Depends: 10.1, 7.9 | Human gate: none
Tasks:
- T10.2.1 Profile model: goals, studied topics, evidence counts, recurring difficulties, progress; observed evidence stored separately from inferred estimates.
- T10.2.2 `LearningGoal` entity with exam dates and priorities (student-supplied only).
- T10.2.3 Profile views with explanations of how each item was derived.
Accept: every profile claim traces to evidence records.

### PART 10.3 - Concept mastery evidence
Master: Stage 9 Part 9.3, sections 2.6, 12.2-12.3 | Depends: 10.2 | Human gate: HG-EXPERT optional (review of update rules)
Tasks:
- T10.3.1 `ConceptMasteryEvidence` records: concept, attempt/source, question type (recall/explanation/transfer), difficulty, hints used, correctness, independence, context variety, timestamp, confidence.
- T10.3.2 Mastery states (not encountered / encountered / studied / practised with help / demonstrated independently / demonstrated in new context / needs revision) computed by transparent rules using recency, attempts, difficulty, help, independence, variety; no percentages unless validated.
- T10.3.3 Evidence-source rules: reading or having something explained increases only "encountered/studied"; only independent performance increases higher states.
- T10.3.4 Simulation tests of update rules with synthetic students; sensitivity checks.
Accept: state transitions match the specification and are explainable.

### PART 10.4 - Misconception history
Master: Stage 9 Part 9.4 | Depends: 5.6, 10.3 | Human gate: none
Tasks:
- T10.4.1 Group repeated mistakes by concept and error type; track occurrences, corrections, reappearance.
- T10.4.2 Detect correction (independent success after intervention) vs relapse; update status with evidence.
- T10.4.3 Surface misconceptions only when teaching the related concept (relevance rules).
Accept: history drives targeted tutoring without noise.

### PART 10.5 - Concept relationship graph
Master: Stage 9 Part 9.5, section 12.1 | Depends: 9.1, 10.3 | Human gate: none
Tasks:
- T10.5.1 Persist concept graph: ids, definitions, prerequisites, related concepts, source references, student evidence, misconceptions, revision state; merge duplicates across documents with provenance.
- T10.5.2 Prerequisite inference with confidence (source-stated vs AI-inferred); student can correct.
- T10.5.3 Graph queries for tutoring (prerequisite check), revision (what to review first) and cross-document linking.
Accept: graph consistent, correctable and queryable.

### PART 10.6 - Revision scheduler
Master: Stage 9 Part 9.6, sections 6.10, 12.4, 13A | Depends: 10.3, 10.5 | Human gate: HG-EXPERT
Tasks:
- T10.6.1 Configurable scheduler starting with SM-2 or a simpler evidence-based interval scheme; adapted for conceptual learning (not only flashcards); inputs: mistakes, weak/uncertain concepts, time since last successful retrieval, upcoming goals/exams, importance and prerequisites, study time available.
- T10.6.2 `RevisionItem` lifecycle; dismiss, postpone, change; track actual performance not reminder opens; explain "why recommended".
- T10.6.3 (13A) Flashcards generated from concepts and Testbook mistakes, source-linked, scheduled by the same engine; study planner and exam countdown views.
- T10.6.4 Local notifications for revision (opt-in; no content in notification text by default).
Tests: scheduler simulation; interval sanity; dismissal handling.
Accept: recommendations are explainable and controllable.

### PART 10.7 - Adaptive question selection
Master: Stage 9 Part 9.7 | Depends: 10.6, 7.6 | Human gate: none
Tasks:
- T10.7.1 Selection policy: weak concepts prioritized, familiar material mixed, interleaving after basic understanding, variety of question formats (avoid repeating one narrow format).
- T10.7.2 Integrate with test generation (7.1) and daily practice sessions.
- T10.7.3 Evaluate on simulated learners and with the recommendation dataset.
Accept: recommendation quality dataset passes.

### PART 10.8 - Cross-document knowledge
Master: Stage 9 Part 9.8, section 5.10 | Depends: 3.7, 10.5 | Human gate: none
Tasks:
- T10.8.1 Multi-document retrieval with scope selection, separate citations per source, duplicate/conflicting definition detection, terminology differences explained, authoritative-source selection by the student.
- T10.8.2 Concept links across files; "compare chapters" workflow.
- T10.8.3 Evaluation: cross-document gold questions; conflict dataset.
Accept: cross-document answers cite each source; conflicts shown.

### PART 10.9 - Personalized teaching
Master: Stage 9 Part 9.9, sections 4.7, 6.7 | Depends: 10.3, 10.4, 5.2 | Human gate: none
Tasks:
- T10.9.1 Policy engine consumes mastery state, misconception history, preferences and teaching-outcome memory to choose depth, examples, hint level start, revision tasks; teaching outcome observations recorded (`TeachingStrategyOutcome`) without causal claims.
- T10.9.2 Relevance guards: unrelated memory never injected; "why am I seeing this?" explanation.
- T10.9.3 A/B-style offline evaluation using simulated and real session logs if the user opts in; personalization must not reduce correctness metrics.
Accept: personalization improves measured appropriateness and does not leak irrelevant memory.

### PART 10.10 - Learning analytics
Master: Stage 9 Part 9.10, section 12.5 | Depends: 10.1-10.9 | Human gate: HG-STUDENTS (comprehension of analytics UI)
Tasks:
- T10.10.1 Progress screens: concepts practised, needing revision, independent performance trend, recurring mistake patterns, Testbook improvement, topics with strong evidence; each item links to its evidence.
- T10.10.2 No unsupported scores or gamified precision; uncertainty and evidence counts visible.
- T10.10.3 Dashboard integration (suggested revision, goals); export of learning data.
- T10.10.4 Usability check that students understand what the analytics mean.
Accept: analytics are understandable and evidence-based.

### STAGE 10 GATE
Deliverables: persistent learning profile, preference and teaching-outcome memory, concept graph, revision scheduler, adaptive practice, analytics, backup/restore.
Checkpoint (master): the app uses evidence from previous sessions to recommend useful revision and adjust teaching while explaining why.

===========================================================================
# STAGE 11 - INTEGRATION, OPTIMIZATION, SECURITY AND BETA
===========================================================================
Purpose: make everything work together reliably, fast, safely and offline, then run a small tester round and produce a release-ready build. (Master: Stage 10.) Store listing and post-launch operations are handled by the owner later.

### PART 11.1 - Integrate all modules and run the Device Validation Round
Master: Stage 10 Part 10.1 | Depends: Stages 0-10 | Human gate: HG-DEVICE (the one consolidated device session, D-010), HG-OWNER (tablet availability)
Tasks:
- T11.1.1 End-to-end flows through stable interfaces: reader -> action -> tutor -> memory update; test -> grade -> Testbook -> evidence -> scheduler; handwriting -> check -> feedback; voice -> answer -> speech; diagram -> source link.
- T11.1.2 Remove slice leftovers, duplicate code, dead feature flags; unify navigation, settings, theming.
- T11.1.3 Integration test suite with a scripted "student week" scenario (import books, study, test, write, speak, revise) run on device.
- T11.1.4 Dependency audit: ensure module boundaries clean; update docs.
- T11.1.5 Device Validation Round, preparation: write `tools/run_device_queue.ps1` that runs every runnable entry of `docs/device-queue.md` on the attached device, stores results under `docs/device-results/<device>/`, and labels each result with the device model; review the queue with the owner and agree the device list (tablet tiers, stylus, or phone/emulator only).
- T11.1.6 Device Validation Round, execution: one session. Run all queued checks (runtime and model speed, SPIKE-A/B/C re-runs, benchmarks, stylus and handwriting, offline airplane-mode flows, restore tests, tester-facing flows). Record pass/fail against each pre-registered threshold. Do not change thresholds after seeing results.
- T11.1.7 Re-plan from the results: update go/no-go for SPIKE-A/B/C, the feature matrix per tier, model catalogue defaults and the risk register; open fixes as tasks in Parts 11.2-11.9. A failed check changes configuration or scope (R14), and is logged in DECISION_LOG.md.
Accept: scripted scenario passes end to end offline on the available device(s), and every queue entry has a recorded result (pass, fail with fix task, or `NOT-RUN` with the reason).

### PART 11.2 - Finalize model management
Master: Stage 10 Part 10.2 | Depends: 2.9, 2.10 | Human gate: HG-DEVICE
Tasks:
- T11.2.1 Final catalogue (all models/components: LLM, embedding, reranker, OCR, speech, handwriting, math) with tier recommendations and licences.
- T11.2.2 Validate compatibility checks, downloads/resume, offline install, updates, removal, rollback, lifecycle under all features; model/embedding change triggers re-embed or index rebuild safely.
- T11.2.3 Disk and RAM budget enforcement; clear user explanations of what is installed/used/needed.
Accept: all model operations safe on all supported tiers.

### PART 11.3 - Optimize inference and retrieval
Master: Stage 10 Part 10.3 | Depends: 11.1 | Human gate: HG-DEVICE
Tasks:
- T11.3.1 Profile real workflows (traces/Perfetto); tune model/quantization per tier, context budgets, retrieval depth, reranking on/off, caching (prompt prefix/KV reuse where supported, retrieval cache with invalidation).
- T11.3.2 Re-run all evaluation datasets after every tuning change; accept only non-regressing changes.
- T11.3.3 Update feature matrix and defaults; publish `docs/eval-results/stage11/PERF.md`.
Accept: Q6-Q8 targets measured and met or limitations logged.

### PART 11.4 - Optimize memory and storage
Master: Stage 10 Part 10.4 | Depends: 11.1 | Human gate: HG-DEVICE
Tasks:
- T11.4.1 Bounded caches everywhere, lazy loading, pagination, incremental indexing, derived-data cleanup (temp files, orphaned indexes) that never touches user-created content.
- T11.4.2 Storage growth report per 100 pages (text, chunks, vectors, renders, strokes, backups); compaction and vacuum jobs.
- T11.4.3 Peak-RAM tests with multiple features in use; leak checks (LeakCanary-style in debug).
Accept: stable memory/storage under stress scripts.

### PART 11.5 - Optimize battery and thermal behaviour
Master: Stage 10 Part 10.5 | Depends: 11.3 | Human gate: HG-DEVICE
Tasks:
- T11.5.1 Long-session tests (2-3 hours study) on each tier: battery drain, thermal throttling, sustained token rate.
- T11.5.2 Schedule heavy indexing/embedding when idle/charging/cool; adapt generation settings under thermal pressure; avoid unnecessary concurrent models.
- T11.5.3 User-visible battery/thermal messaging when quality or speed is reduced.
Accept: documented battery/thermal profiles per tier; no thermal shutdowns.

### PART 11.6 - Validate full offline operation
Master: Stage 10 Part 10.6, section 15.4 | Depends: 11.1 | Human gate: HG-DEVICE
Tasks:
- T11.6.1 Airplane-mode runs of all core flows on every supported device: open indexed documents, search/retrieve, explain, follow-ups, generate tests, save answers, Testbook review, memory retrieval, voice, handwriting, diagrams.
- T11.6.2 Network audit: instrument/inspect to prove no unexpected network calls (only user-triggered model/catalogue downloads); document optional online features.
- T11.6.3 Publish `docs/offline/OFFLINE_REPORT.md` with per-device results.
Accept: Q12 met on supported devices.

### PART 11.7 - Privacy and security self-review
Master: Stage 10 Part 10.7, sections 14, 14A | Depends: 11.1 | Human gate: none
Tasks:
- T11.7.1 Review storage, permissions, backups, logs (content-free verification by log scanning), encryption and key handling, deletion semantics, export, optional cloud pathways (disabled by default), prompt-injection defenses.
- T11.7.2 Run the safety/injection datasets and a manual red-team of documents/handwriting/voice inputs; fix findings.
- T11.7.3 Complete the licence inventory and generated licence report; third-party notices screen; confirm no copyrighted material, test files or private data are in the release build.
Accept: review report with all critical/high findings closed.

### PART 11.8 - Reliability and recovery tests
Master: Stage 10 Part 10.8, section 15.3 | Depends: 11.1 | Human gate: HG-DEVICE
Tasks:
- T11.8.1 Fault-injection suite: insufficient storage, interrupted/failed model download, corrupt model file, unsupported device/model, low-memory termination, backgrounding during inference, restart during indexing, corrupt database or vector index, missing original file, OCR failure, empty/unreadable PDF, unsupported language, thermal throttling, user cancellation, interrupted backup/restore.
- T11.8.2 Database migration tests from every previous schema version; backup restore tests across versions.
- T11.8.3 Verify no silent data loss in any scenario; user-visible recovery messages.
Accept: all scenarios recover gracefully; Q11 holds.

### PART 11.9 - Tablet compatibility and accessibility testing
Master: Stage 10 Part 10.9 | Depends: 11.1 | Human gate: HG-DEVICE
Tasks:
- T11.9.1 Matrix test across device tiers, screen sizes, stylus hardware, orientations, keyboard, Android versions in scope; split-screen/foldables.
- T11.9.2 Accessibility audit (TalkBack, text scaling, contrast, switch access basics, dyslexia supports, motor accessibility of stylus UI); fix.
- T11.9.3 Publish `docs/devices/COMPATIBILITY_REPORT.md` and the final declared supported-device list (only devices actually tested).
Accept: declared support is evidence-backed.

### PART 11.10 - Release candidate and tester round
Master: Stage 10 Part 10.10, section 17A.1 | Depends: 11.1-11.9 | Human gate: HG-STUDENTS (informal testers), HG-ACCOUNT (release signing key, owner only), HG-OWNER
Tasks:
- T11.10.1 Produce a signed release-candidate build (the owner creates and holds the signing key; the owner chooses how it is distributed later; no store paperwork in this plan).
- T11.10.2 Optional in-app feedback and a local diagnostics export the user can choose to send; no telemetry by default; private learning content is never included.
- T11.10.3 Known-limitations list and onboarding material.
- T11.10.4 Informal follow-up with testers; prioritize correctness, offline reliability and teaching quality over new features.
- T11.10.5 Triage loop: severity rules, fix cadence, regression reruns of all datasets for every fix.
Accept: release candidate installs and runs offline; tester feedback triaged.

### STAGE 11 GATE
Deliverables: integrated application, optimized local AI experience, privacy/security review, device compatibility report, offline test report, beta build, known-limitations list.
Checkpoint (master): the app is stable on its declared supported devices, works offline for core learning workflows, preserves user data and meets the defined quality and performance criteria.
Milestone 3 (Stages 10-11) review: adaptive learning beta complete. Record in PROJECT_LOG.md. END OF PLAN SCOPE.

---------------------------------------------------------------------------
## APPENDIX A - MASTER PLAN COVERAGE MATRIX
---------------------------------------------------------------------------
Every master-plan section maps to at least one part. If you find a requirement without a home, add a DECISION_LOG entry and a task, do not drop it.
| Master section | Covered by parts |
|---|---|
| 1 Product definition / goals G1-G12 | 1.1, 1.10, all feature parts; G11-G12: 6.x, 5.7, 11.7 |
| 1A Target user, curriculum, language | 1.1, 1.8, 3.2, 3.5, 6.1, 9.7, 9.9, 11.9 |
| 2 Principles (local AI, teaching built in, memory, originals, evidence, honesty) | Rules R1-R20; 2.x, 5.x, 8.7, 10.3 |
| 3 Architecture (layers, runtime, abstraction, models, tiers, specialized, background) | 0.2, 1.3-1.7, 2.1-2.10, 3.1, 11.2 |
| 3A Reliability layer | 2.7, 2.14, 3.9, 7.2, 9.2, 11.8 |
| 3B Device matrix, onboarding, delivery | 1.4, 2.3, 2.9, 2.10, 11.2, 11.9 (first-run onboarding UI: 2.9/4.1) |
| 4 Persistent memory (categories, layout, entities, write/retrieve, provenance) | 1.10, 2.5, 5.9, 7.9, 10.1-10.5 |
| 5 Ingestion, search, retrieval, citations, cross-document, incremental, eval | 2.11-2.14, 3.1-3.10, 10.8 |
| 6 Teaching framework (research, library, policy, modes, hints, Socratic, adaptive, misconception, fading, retrieval practice, feedback, metacognition, effectiveness) | 1.9, 5.2-5.10, 6.7, 10.6, 10.9 |
| 6A Subject families, verified reasoning | 6.1-6.10, 7.2, 7.8, 8.9 |
| 7 Contextual actions (Explain, Expand, Shorten, Ask, Test, Visualize) | 4.5, 5.1, 5.3, 5.4, 7.1, 9.1-9.3 |
| 8 Tests, evaluation, Testbook, integrity | 7.1-7.10 |
| 9 Handwriting and stylus | 4.7, 8.1-8.10 |
| 10 Visual learning and diagrams | 9.1-9.6 |
| 11 Voice | 9.7-9.10 |
| 12 Adaptive learning, mastery, scheduler, analytics | 10.2-10.10 |
| 13 UX and screens (dashboard, library, reader, tutor, notebook, Testbook, memory, model manager) | 1.2, 4.1-4.9, 7.9, 10.1, 10.10, 2.9 |
| 13A Candidate features | 1.1 (decisions), 3.1 (camera), 7.1 (past paper), 10.1 (migration), 10.6 (flashcards, planner), 4.9 (accessibility) |
| 14 Privacy, security, data ownership, deletion | 1.8, 1.10, 4.2, 10.1, 11.7 |
| 14A Safety, copyright, licensing, injection (legal/minors paperwork dropped, D-006) | 1.8, 2.7, 5.7, 11.7 |
| 15 Performance, reliability, failure handling, offline validation | 2.10, 4.10, 11.3-11.8 |
| 16 Roadmap | Stages 0-11 of this plan (renumbered, plan section 0.5) |
| 17 Methodology, test suites, datasets, human review, versioning, gates | Plan sections 1, 7; 0.4, 0.6; stage gates |
| 17A User research and efficacy study | 1.2, 2.16, 4.10, 5.10, 11.10 |
| 18 Milestones | Stage 6, 9, 11 milestone reviews |
| 19 Risks 1-18 | 1.10 (register); mitigations distributed across parts |
| 20 References | 1.5, 1.9, 1.7 (verify at execution time) |
| 21 Implementation rules 1-38 | Plan sections 1.5 and 2 (R1-R20) and per-part tasks |
| 22 Definition of success | Stage 11 gate; Part 11.1 scripted scenario |

---------------------------------------------------------------------------
## APPENDIX B - HUMAN GATE REGISTRY (planned)
---------------------------------------------------------------------------
| Gate area | Parts | What is needed |
|---|---|---|
| Owner decisions | 0.1, 0.3, 1.1, 1.10, 2.9, 6.1, 6.8, 11.10 | Roles/budget; launch segment, languages, feature scope, app name; spec approval; catalogue hosting; launch subjects/modules; beta distribution |
| Devices | 0.5, 1.4, 1.5, 1.6, 2.2, 2.6, 2.8, 2.10, 2.13, 2.15, 3.2, 3.5, 4.3, 4.7, 4.8, 4.10, 6.2, 6.6, 7.7, 8.1-8.3, 8.5, 8.6, 8.10, 9.3, 9.6, 9.7, 9.9, 9.10, 10.1, 11.1-11.9 | Physical tablets of entry/mid/high tier, at least one with stylus; running benchmarks/tests; airplane-mode checks |
| Assets | 0.4, 1.7, 3.1, 8.2, 8.5 | Seed documents (licences verified), model/dataset download approvals, handwriting and math samples from the owner and friends |
| Testers (informal) | 1.2, 2.16, 4.10, 5.10, 8.10, 9.10, 10.10, 11.10 | A few real users (owner and friends) try the app |
| Teacher review (optional, never blocks) | 1.9, 3.10, 5.5-5.8, 6.1, 6.4, 6.9, 6.10, 7.2, 7.4, 7.5, 7.8, 7.10, 8.9, 9.1, 9.5, 10.3, 10.6 | The owner's teacher or another trusted person reviews a sample |
| Accounts | 0.1, 0.2, 11.10 | CI host/remote, signing keys for beta; the agent never creates accounts or handles credentials |

---------------------------------------------------------------------------
## APPENDIX C - GLOSSARY
---------------------------------------------------------------------------
Part: a work package (Stage.Part). Task: a numbered item inside a part. Gate: stage completion checklist. HG: human gate. Provider: replaceable AI component behind an interface. Context package: the compact, source-labelled input assembled for the model. Tier A/B/C: decision criticality (plan section 3A in the master plan). Verified: result checked by a deterministic tool. Original: user-supplied file or handwriting, immutable. Derived: anything computed from originals (chunks, embeddings, recognized text, summaries), always rebuildable and labelled.

END OF AI BUILD PLAN
