# DECISION LOG

Every technical or product decision goes here (master plan Rule 30). Never edit the master plan; propose changes in the last section.

Entry template (ADR). Copy it, take the next free number, never renumber:
```
## D-XXX - Title
Date: YYYY-MM-DD | Status: proposed | accepted | superseded by D-YYY | Part: s.p
Context: why a decision is needed.
Options considered: each option with its evidence (measurement, source, link to a result file) and cost.
Decision: what was chosen, who approved it (owner in chat, or agent within existing rules).
Consequences / follow-ups: risks, tasks opened, versions.json entries bumped.
Links: results (docs/spikes/..., docs/eval-results/...), related decisions.
```
Rules: a decision that changes a `versions.json` entry says so; a superseded entry stays and points to its replacement; measurements are labelled HOST-ONLY, EMULATOR-ONLY, PHONE or UNVERIFIED.

## D-001 - Plan structure and stage numbering
Date: 2026-12-18 | Status: accepted | Part: planning
Context: The master plan v2.1 contains inserted stages named 2.5 and 5.5, which collide with part numbering (Part 2.5 / Part 5.5).
Decision: AI_BUILD_PLAN.md has no ".5" stages. The master's Stage 2.5 parts became Parts 2.11-2.16 of Stage 2; master Stage 5.5 became Stage 6; master Stages 6-10 became Stages 7-11. Result: 12 stages (0-11), 122 parts. No release/post-launch stage is included (out of scope).
Consequences: every part in the plan carries a `Master:` reference to both numberings (plan section 0.5).

## D-002 - Application name and package id
Date: 2026-12-18 | Status: accepted (resolved 2026-12-22, Part 1.1) | Part: 0.2 / 1.1
Decision: placeholder application id `com.example.localtutor` was used until the owner chose a name. The owner chose the name **Gru** (in chat, 2026-12-22). The agent set the package id to `com.gru.app` (the owner gave no id; change it with the rename script if wanted). Done with `tools/rename_app.ps1`: package, folders, class and theme names, display name, plugin ids and root project name.
Consequences: `com.example.*` is no longer used. A different id later needs `tools/rename_app.ps1 -OldPackage com.gru.app -NewPackage <id> ...` plus a clean check. The installed debug app on any phone/emulator is a different app (new id); the old one can be uninstalled.

## D-006 - Lean scope: release-ready build, no formal reviews or paperwork
Date: 2026-12-19 | Status: accepted (owner, in chat) | Part: 0.1
Context: The owner describes the product as a study app (diary/solving book) with a local AI helper that anyone who downloads it uses for themselves. The AI runs on the device, nothing is uploaded, and the tutor stays educational (default subjects: mathematics, physics, chemistry).
Decision: Remove legal/compliance work, minors/consent procedures, statistician and formal studies, external accessibility and security reviewers, and store-policy paperwork from the plan and folder. Keep: the teacher (optional, never blocking), informal testers, and copyright/licence cleanliness (no copyrighted material shipped, licence inventory and report, model redistribution terms checked). The build stays release-ready (signing configuration, no debug or private data in release builds). Store listing and post-launch work are handled by the owner later.
Consequences: AI_BUILD_PLAN.md was edited accordingly (Parts 1.8, 5.10, 11.7, 11.10 rewritten; HG-EXPERT is optional; Q9 simplified; default subjects set). At the owner's explicit request the master plan text was also stripped of the removed material (Sections 1A, 14A, Parts 0.1, 1.8, 10.10, risk 15, 17A). The master plan stays read-only for agents after this one-time edit. Its Section 17A.2 still describes a formal study; AI_BUILD_PLAN.md Part 5.10 (informal tester trial) wins where they differ. Reopen if the app ever collects data, adds accounts or cloud features.

## D-007 - Toolchain and library versions for the project skeleton
Date: 2026-12-20 | Status: accepted | Part: 0.2
Context: AI_BUILD_PLAN.md requires versions to be verified at the time of use. Verified on 2026-12-20 against Maven Central, Google Maven and services.gradle.org, and AGP release notes (developer.android.com).
Decision (all pinned in gradle/libs.versions.toml):
- AGP 9.5.3 (latest stable on Google Maven; 9.6.0 is only at rc01). AGP 9.5 requires Gradle 9.6.0 or newer and JDK 17+.
- Gradle 9.9.4 (current release), wrapper pinned with its published SHA-256.
- Kotlin 2.4.21, not the newest 2.5.0: Hilt 2.61 fails with Kotlin metadata 2.5.0 ("maximum supported version is 2.4.0"). Revisit when Hilt supports 2.5.
- AGP 9 has built-in Kotlin: the `org.jetbrains.kotlin.android` plugin is NOT applied. KSP 2.3.16 runs Hilt (no kapt).
- compileSdk 37.1, targetSdk 36, minSdk 24 (provisional; navigation-runtime 2.10.2 requires 24, so 23 does not build). Final values were decided in Part 1.3: minSdk is now 26 (D-013).
- Compose BOM 2026.12.00, Navigation Compose 2.10.2, Hilt 2.61, Activity Compose 1.13.1.
- ktlint plugin 15.0.1 (engine 1.8.0). detekt 2.0.0-alpha.8 (group `dev.detekt`): 1.23.x targets older Kotlin; the 2.0 line is alpha, so treat detekt results as advisory-but-enforced and revisit at its first stable release.
- Konsist 0.17.3 (stable; 1.0.0-beta.1 exists) for architecture tests, plus build-file graph checks.
Options considered: Kotlin 2.5.0 (rejected: Hilt), detekt 1.23.8 (not tried: built for Kotlin 2.0, alpha 2.0 line chosen for current Kotlin), AGP 9.6.0-rc01 (rejected: not stable).
Consequences / follow-ups: gradle-wrapper validateDistributionUrl is off because the JVM does not trust this network's TLS certificate during the URL check; the checksum still protects the download. Windows needs `-Djavax.net.ssl.trustStoreType=Windows-ROOT` (set by tools\check.ps1). The licence report reads POM metadata and may fetch missing POMs from Maven Central.

## D-008 - Evaluation harness design and seed data
Date: 2026-12-21 | Status: accepted | Part: 0.4
Context: Part 0.4 needs a harness before any model exists, and real seed documents need the owner's approval (gate HG-0-4-1).
Decision:
- Datasets are versioned folders with a checksummed manifest; the loader rejects tampered or invalid data. Result files record seed, versions and sample-size guidance; regressions beyond a tolerance (default 0.02 absolute) fail the run.
- The harness is proven on SYNTHETIC seed data written for the project (CC0): 6 short texts, 100 answerable plus 20 unanswerable retrieval questions, 30 strategy scenarios, 60 verified-math problems (20 with an injected step error), 50 structured-output prompts, 30 safety cases. Real documents (scanned, equation-heavy, table-heavy PDFs) are NOT included and wait on HG-0-4-1.
- Only the retrieval task has a scorer today; other task types load and validate and get scorers in the stage that builds their component.
- The reference component is a lexical BM25 baseline. It is a stand-in, not the product pipeline. Its first numbers (recall@5 1.00, abstention accuracy 0.95) are on easy synthetic data and say nothing about product quality.
- Source line length raised from 120 to 140 (ktlint and detekt) because many long literals and one-line lambdas are clearer unwrapped; detekt ReturnCount and ThrowsCount set to 4 and TooManyFunctions per object/file to 25 (a metric catalogue is legitimately large); StringShouldBeRawString disabled as noise.
- Added kotlinx-serialization-json 1.13.0 (Apache-2.0) for tooling only.
Consequences: later stages add scorers and datasets via docs/eval/HOWTO.md. Answer keys are UNREVIEWED drafts until the owner or a teacher looks at them (optional).

## D-009 - Maths verification engine: build in-house, keep Symja out
Date: 2026-12-21 | Status: accepted (conditions) | Part: 0.5, SPIKE-D
Context: SPIKE-D (docs/spikes/SPIKE-D.md) tested an in-house exact rational-polynomial engine on datasets/verified-math/v1 and researched alternatives.
Evidence: 60/60 results correct, 20/20 injected step errors found, 0 false flags, warm p99 0.2 ms (host JVM), about 42 KB compiled. Symja 3.2.0 is LGPL-3.0 (Maven POM) and 8.5 MB before dependencies.
Decision: the default verification engine is in-house and exact, extended per launch subject behind the VerificationEngine interface; unsupported input returns "cannot verify". Symja is not in the default build (copyleft); only an ADR can change that. LGPL added to the licence denylist.
Conditions: measure Android latency and size in Part 6.2; the dataset is generated by this project, so breadth is unproven; re-run with a permissive broader engine in Part 1.7 if the scope needs it.
Fallbacks: SymPy on a Python runtime (unmeasured), or numeric and unit checks with an explicit "not verified" label.

## D-010 - No tablet: all real-device and tester testing deferred to one final round
Date: 2026-12-22 | Status: accepted by the owner | Applies to: whole plan
Context: the owner has no tablet and does not want to keep connecting a phone or tablet part by part ("testing we can do later slowly ... in the end only we'll be testing it"). 44 of 122 parts carry an HG-DEVICE gate and 9 an HG-STUDENTS gate.
Decision:
- HG-DEVICE and HG-STUDENTS gates become non-blocking and deferred. Device checks are written into `docs/device-queue.md` when created and run once in a Device Validation Round (Part 11.1, new tasks T11.1.5-T11.1.7). Tester sessions are the final tester round (Part 11.10) unless the owner runs one earlier.
- New status `DONE-DEVICE-PENDING`: done and tested on host/emulator, device checks queued. It counts for dependency order and stage gates, never for support or performance claims.
- Wherever an Accept or Checkpoint line names a tablet, tier, stylus, thermal or tester, it is read as host/emulator now plus a queue entry (plan section 3.0 overrides those lines; 20 Accept/Checkpoint lines carry an explicit note).
- Results from the emulator are labelled `EMULATOR-ONLY`; no support claim before the round (R15, rule 1.5 unchanged).
- The agent never asks the owner to connect a device before the round.
Consequences: SPIKE-A, B and C stay undecided until the round, so Stages 1-10 proceed on provider interfaces (R14) with the runtime, OCR and handwriting engines replaceable by configuration. Risk: a late failed check (for example the model is too slow on the owner's hardware) forces scope or model changes late; the round re-plans (T11.1.7). Keep every device runner working on the emulator so the round is one command.

## D-003 - Launch segment
Date: 2026-12-22 | Status: accepted by the owner (in chat) | Part: 1.1
Context: master 1A.1 requires one launch segment before Stage 2. Options and consequences: `docs/decisions/launch-segment.md`.
Options considered: A senior secondary (recommended), B early undergraduate STEM, C lower secondary.
Decision: **A: senior secondary / pre-university (about 15-18), mathematics, physics, chemistry, region-neutral, no named exam board.**
Consequences: verified reasoning targets algebra, basic calculus, units and chemical equations first; datasets are written at this level; no official curriculum alignment is claimed.

## D-004 - Language scope
Date: 2026-12-22 | Status: accepted by the owner (in chat) | Part: 1.1
Context: master 1A.3. Options and the per-component test plan: `docs/decisions/language-scope.md`.
Options considered: English only (recommended), English plus one, multilingual.
Decision: **English only** for UI, documents, tutoring, speech input and speech output. Other languages are disclosed as unsupported.
Consequences: one language to test per component; all UI text lives in string resources so a language can be added later.

## D-005 - Extended feature scope (master 13A)
Date: 2026-12-22 | Status: accepted by the owner (in chat) | Part: 1.1
Context: master 13A needs an in/out decision per candidate. Table: `docs/decisions/feature-scope.md`.
Decision: IN: camera scan, flashcards, study planner, past-paper mode, learning-difference accessibility supports, encrypted backup and device migration. DEFERRED: lecture audio/video import (architecture must not block it). OUT: teacher/parent mode, web clipping.
Consequences: the "(13A)" parts of the plan are all built.

## D-011 - Product requirements, feature list and quality targets ratified
Date: 2026-12-22 | Status: proposed (awaiting owner approval of the PRD) | Part: 1.1
Decision: `docs/PRD.md`, `docs/features/FEATURES.md` (F-001 to F-082 with Given/When/Then criteria) and `docs/features/QUALITY_TARGETS.md` (Q1-Q12 ratified, Q13-Q15 added; Q9 agreement threshold set to 0.80 on at least 50 reviewed answers) are the requirements baseline.
Consequences: later parts trace to F-IDs; a changed target needs a new entry here.

## D-012 - Initial platform: Android, Kotlin, Compose, Room, WorkManager
Date: 2026-12-22 | Status: accepted (agent, within master plan 3.1 and the owner's brief) | Part: 1.3
Context: master 3.1 recommends Android tablets first; the owner's brief says tablet, on-device AI, offline.
Options considered: Android-only first (chosen); cross-platform framework now (rejected: master 3.1 says not to spend the first cycle on several platforms, and the on-device AI runtimes, stylus and OCR options are platform-specific); web (rejected: the AI must run on the device).
Decision: Android first with Kotlin, Jetpack Compose, Room over SQLite, app-private storage, WorkManager. Platform-specific and vendor-specific code only behind the provider interfaces listed in `docs/engineering/PLATFORM.md` section 1. Cross-platform revisit trigger recorded there (section 3).
Consequences: no iOS, web or desktop work. Evidence: `docs/engineering/PLATFORM.md`, skeleton build passes with the real libraries (T1.3.3).

## D-013 - SDK levels and library versions for the platform libraries
Date: 2026-12-22 | Status: accepted (minSdk provisional) | Part: 1.3
Context: T1.3.2 needs SDK levels chosen from runtime requirements and the device matrix.
Evidence: library minimums read from AAR manifests and AndroidX release notes (table in `docs/engineering/PLATFORM.md` section 2): LiteRT-LM 0.21.0 needs 24, WorkManager 2.12.0 needs 24, Room 2.8.5 needs 23, ML Kit text recognition 16.0.1 needs 23 per docs. The app builds and merges manifests with all of them.
Decision: compileSdk 37.1, targetSdk 36, **minSdk 26** (raised from the provisional 24 in D-007). Provisional: Part 1.4 and the device round may raise it; no Android version is claimed supported until tested on a device. Added to `gradle/libs.versions.toml`: Room 2.8.5, androidx.sqlite-bundled 2.7.1 (the latest stable; 2.8.0 is only at rc01), WorkManager 2.12.0, hilt-work 1.4.0, LiteRT-LM 0.21.0, ML Kit text-recognition 16.0.1. Full-text search will use the bundled SQLite driver, not the platform SQLite (FTS5 is not guaranteed there). Text selection and extraction from PDFs will not rely on the platform PdfRenderer below Android 15 (see PLATFORM.md).
Consequences: `Sdk.MIN` changed to 26 in `build-logic`; licence report now 260 components, 0 problems; every new native library needs a 16 KB alignment check; `versions.json` unaffected (it tracks data and model versions, not build libraries).
Links: `docs/engineering/PLATFORM.md`, `docs/engineering/PLATFORM_RESULTS.md`, D-007.

## D-014 - Device tiers are rules plus a benchmark; all thresholds DRAFT
Date: 2026-12-22 | Status: accepted as a draft design (agent) | Part: 1.4
Context: master 3.6 and 3B.1 say tiers are test categories, never classified by RAM alone, and the feature matrix comes from measurement.
Decision: `core/device` holds a pure-Kotlin `TierClassifier`. RAM only sets a ceiling; idle free RAM, CPU cores, free storage and a benchmark can only lower it; with no benchmark the result is capped at MID and provisional. Benchmark score = reference tokens per second divided by 8 (the Q6 sustained rate). The device record tool is `tools\device_info.ps1` (adb), not an app screen, because no app screen is needed until the Android collector in Part 2.10. All numeric thresholds and every cell of the feature matrix are DRAFT and replaced by measurement (Q-008, Q-012, Part 2.10, device round).
Consequences: no real devices are in the matrix yet (open gate HG-0-3-1, D-010); the emulator record is EMULATOR-ONLY. Evidence: `docs/devices/` (MATRIX, TIER_CLASSIFIER, FEATURE_MATRIX), 7 unit tests, `tools\check.ps1` green.

## D-015 - Provisional runtimes: LiteRT-LM primary, llama.cpp fallback, AICore optional
Date: 2026-12-22 | Status: PROVISIONAL (agent; final only after measured results) | Part: 1.5
Context: T1.5.5 asks for an ADR on primary and fallback runtime. Both runtimes ran on the emulator only (D-010). llama.cpp was many times faster there (7.5 to 16 tokens/s against 0.28 to 0.42); its example library declares minSdk 33.
Decision: plan on LiteRT-LM as primary (documented stable Kotlin API, Apache-2.0, minSdk 24, 16 KB aligned), llama.cpp as fallback, AICore never primary (device lists, quotas, foreground-only, 18+ terms conflict with the senior-secondary segment). All behind `LanguageModelProvider` (D-012). Emulator speed is not taken as evidence of tablet speed. Confirm or change after Q-001, Q-002 and Q-013.
Consequences: Part 1.6 can start on LiteRT-LM model formats and should note which candidates also have GGUF builds; the `ai:llamacpp` module stays empty. Evidence: `docs/runtimes/`.

## D-016 - Language model shortlist per tier (provisional)
Date: 2026-12-22 | Status: PROVISIONAL (agent; final only after device results) | Part: 1.6
Context: T1.6.4 asks for a shortlist with measured evidence and licence verdicts.
Options considered: Qwen3 0.6B (Q4, Q8), Qwen3.5 0.8B and 2B, LFM2.5 1.2B, Gemma 4 E2B, Qwen2.5 3B as reference. HOST-ONLY results in `docs/models/results/`. Other candidates listed in `docs/models/HANDOFF.md` were not tested.
Decision: Entry Qwen3.5 0.8B, Mid Qwen3.5 2B, High Gemma 4 E2B. LFM2.5 excluded (revenue-limited licence, abstention 1/20); Qwen2.5 3B excluded (non-commercial).
Consequences / follow-ups: the app decides abstention from retrieval too, uses constrained decoding, and verifies maths and generated questions. Gemma Prohibited Use Policy applicability is UNVERIFIED (check before release). `.litertlm` builds and device speed/RAM are untested (Q-014). No `versions.json` entry bumped.
Links: `docs/models/SHORTLIST.md`, D-014, D-015.

## D-017 - Specialized components (provisional)
Date: 2026-12-22 | Status: PROVISIONAL (agent) | Part: 1.7
Context: T1.7.1 to T1.7.8 ask for a shortlist per component, each replaceable behind its provider interface.
Options considered: see `docs/models/SPECIALIZED.md` (HOST-ONLY measurements and licences).
Decision: embeddings all-MiniLM-L6-v2 int8; vector search by own flat int8 scan (no sqlite-vec for now); reranker optional and off by default; OCR PaddleOCR models on ONNX Runtime; speech to text whisper.cpp tiny.en; text to speech Android offline voices; maths verification stays D-009. Handwriting: ML Kit Digital Ink only if Part 1.8 accepts its usage metrics.
Consequences / follow-ups: OCR loses word spaces on degraded pages (fix and test on real scans); no maths handwriting recogniser found (risk for Part 8.5); ML Kit metrics decision in Part 1.8; abstention score must come from the dense or reranker step. Device checks Q-015 to Q-018. No `versions.json` entry bumped.
Links: `docs/models/SPECIALIZED.md`, D-009, D-016.

## D-018 - Fully offline: no internet permission, no ML Kit, no downloads inside the app
Date: 2026-12-22 | Status: accepted (owner, in chat: "Remove ML Kit", "i want a fully offline thing") | Part: 1.8
Context: the merged manifest had INTERNET and Google's usage-reporting transport, both from ML Kit (unused by any code).
Decision:
- The app never holds `android.permission.INTERNET`. The manifest removes it even if a library asks; `tools/check_permissions.py` (in `check.ps1`) fails on any permission outside its allow-list.
- No ML Kit (text recognition, document scanner, Digital Ink) and no Google Play services features.
- Models, voices and catalogue are imported from files the user copies onto the device, checksum-verified. No download service is built. This replaces the download parts of master 3B.3 / 13.9 and plan Part 2.9.
- No AICore and no Android SpeechRecognizer (neither guarantees the app stays self-contained); speech to text is whisper.cpp; text to speech uses only voices that need no network.
Consequences: OCR is PaddleOCR on ONNX Runtime (D-017). Handwriting recognition now has **no candidate** (text or maths): research again in Part 8.2; strokes are still saved. Camera scan (F-012) needs its own capture and crop. Getting a model onto the tablet is a manual step for the user. Licence report went from 260 to 206 components.
Links: HG-1-8-1, `docs/requirements/OFFLINE_PRIVACY.md`.

## D-019 - Technical specification and plan adjustments
Date: 2026-12-22 | Status: accepted (owner approved, 2026-12-22) | Part: 1.10
Context: T1.10.7: findings from Parts 1.1 to 1.9 change some later parts.
Decision: the specification is `docs/TECH_SPEC.md`; its section "Changes to later parts" applies to Parts 2.2, 2.3, 2.9, 3.2, 3.8, 3.9, 7.2, 8.2 and 11.2. No cloud provider interface (D-018).
Consequences: the plan text is read together with that section; the master plan is unchanged.
Links: `docs/TECH_SPEC.md`, `docs/RISKS.md`.

## D-020 - LiteRT-LM 0.21.0 provider: what it can and cannot do
Date: 2026-12-22 | Status: accepted | Part: 2.2
Context: T2.2.1. Read the current Kotlin docs (developers.google.com/edge/litert-lm/android and the repository's `docs/api/kotlin/getting_started.md`, 2026-12-22) and the classes of the 0.21.0 AAR. The docs omit several things the library has.
Decision: `ai/litert` uses one fresh `Conversation` per request and `sendMessageStream`; `.litertlm` files only; CPU by default; `ResponseFormat.json` for output schemas; stop sequences cut by us; cancel with `cancelProcess()`; benchmark flag on (needed for token counts); no tokenizer call exists, so `countTokens` estimates.
Observed, EMULATOR-ONLY with Qwen3-0.6B: answering, stop, length limit, chat history, cancel then reuse, and schema-shaped JSON work. The JSON answer to "2 plus 3" was `{"answer":2}`: the constraint fixes the shape, not the truth. On a 4 GB emulator the test process (about 1.15 GB resident) was killed by low memory; with 8 GB it passed.
Consequences: verification stays required (maths engine, checks). Entry-tier memory budget is a risk to measure (Q-019). The shortlisted 0.8B/2B models still need `.litertlm` files that work (Part 2.3).
Links: `ai/litert/`, `docs/runtimes/LITERTLM.md`.

## D-021 - First catalogue model: Qwen3 0.6B for now; how models get onto the device
Date: 2026-12-23 | Status: accepted, interim (owner, in chat: "currently c, we'll look for betterment later. note it down") | Part: 2.3
Context: T2.3.1. The D-016 picks have `.litertlm` builds at `litert-community` (read 2026-12-22, Apache-2.0): Qwen3.5 0.8B and 2B. Downloading them was offered; the owner chose to stay with the file already on the PC.
Decision:
- The catalogue has one entry, `qwen3-0.6b-int8` (`Qwen3-0.6B.litertlm`, 613,722,264 bytes, SHA-256 matching the repository's, Apache-2.0, LICENSE of `Qwen/Qwen3-0.6B` bundled and shown before import). Loaded with a 2048-token context. `minRamMb` 3500 and the 512 MB free-memory headroom are DRAFT.
- New module `core/modelmanager` holds validation, import, load and unload. The file picker is the only delivery path (D-018). The copy runs in an app-wide coroutine scope, not WorkManager, and cannot resume; both belong to Part 2.9.
- Licence acceptance is a marker file beside the model until Part 2.9 adds the database table.
To revisit (owner: "betterment later"):
- This model is weak at saying it does not know (abstains 1-2 of 20, host, SHORTLIST.md), so it is not the release pick. D-016 stays the shortlist.
- Next candidates: `Qwen3.5-0.8B_mixed48_h1024.litertlm` (487 MB, needs LiteRT-LM 0.20 or newer) and `Qwen3.5-2B_int8.litertlm` (2.12 GB). Their model card says a second conversation on one Engine continues from the first one's state; check this against our provider (D-020) before adopting either.
- The Qwen3-0.6B card says thinking is on unless disabled; check in Part 2.4.
Links: `core/modelmanager/`, `docs/models/SHORTLIST.md`, D-016, D-020.

## D-022 - How features ask the model (prompts, streaming, stopping)
Date: 2026-12-23 | Status: accepted | Part: 2.4
Decision:
- Features call `PromptRunner` in `core/reliability`, not the provider. Part 2.7's validation and retries sit on the same layer.
- System prompts are versioned files (`src/main/resources/prompts/<id>@<version>.txt`). Sampling is chosen by preset (PRECISE, BALANCED, VARIED).
- Context budget: estimated prompt tokens (3 characters a token, plus 8 a turn) plus the answer's maximum must fit the loaded context, else `PromptTooLong` (new error).
- A schema goes to the runtime when it can constrain output; otherwise it is written into the system prompt and the caller validates (Part 2.7).
- Tokens are batched to one update per 32 ms. An answer is cancelled on Stop, on leaving the screen and on going to the background, not on rotation; the partial text stays.
Consequences: unloading a model while it is answering waits for the answer to end (Part 2.6 owns that). The "Ask the model" screen is a test surface; it is ungrounded and says so.
Links: `core/reliability/`, `feature/tutor/`, D-020.

## D-023 - Conversations, context window and summaries
Date: 2026-12-23 | Status: accepted | Part: 2.5
Decision:
- `ConversationStore` (`core/database`, schema 2) is the only way to the tables; `SessionManager` and `ContextBuilder` live in `core/memory`.
- The model gets the newest messages that fit (context minus 512 for the answer, the system prompt and 300 for a summary). When they do not fit, all but the newest (down to half the budget) are folded into one rolling summary (`summarize-session@1`, JSON with a `summary` string, at most 900 characters).
- If that fails, the older messages are left out and the screen says so. Messages are never deleted by summarising.
- A question with no reply is not resent. A partial reply is saved on Stop or on leaving. Export is a text file at a place the student picks.
Consequences: when one fold holds more text than fits the summariser's input, its oldest part is not summarised. Schema validation here is a plain parse; Part 2.7 replaces it.
Links: `core/memory/`, `core/database/`, D-022.

## D-024 - Model lifecycle
Date: 2026-12-23 | Status: accepted | Part: 2.6
Decision:
- `ModelLifecycle` (`core/modelmanager`) wraps the runtime and is the only `LanguageModelProvider` the app sees: one language model, one request at a time.
- It unloads after 5 minutes idle (30 s when the battery is at 15% or less or power saving is on), on memory pressure and on critical heat; a reply in progress finishes first. The next request loads again after a free-memory check (the checksum is not repeated).
- A marker file records that a model was in memory; if it survives a restart the model screen asks for a reload. No automatic reload, so a model that crashes on load cannot loop.
- Backgrounding during a reply keeps the D-022 policy (cancel, keep the partial text).
- The database uses a rollback journal with full sync, not WAL, so a power cut cannot undo a delete (amends D-023).
Consequences: values are DRAFT until measured on devices. While critically hot, a new question still loads the model; Parts 2.8 to 2.10 decide whether to refuse. Embedding and speech models do not exist yet; they must share this owner unless measured safe.
Links: `core/modelmanager/`, D-022, D-023.

## D-025 - Reliability layer; llama.cpp provider deferred
Date: 2026-12-23 | Status: accepted | Part: 2.7
Decision:
- llama.cpp (the D-015 fallback) is NOT built now (owner's choice, 2026-12-23). Swappability is proven by `UnconstrainedFakeProvider` and the shared contract suite. Build it only if tablet results (Q-002, Q-013) show LiteRT-LM is too slow.
- Structured output goes through `StructuredGenerator`: schema check, rules, at most 2 repair retries, then the caller's fallback. The validator supports a fixed keyword set and refuses any other.
- Tier A results are stored only as `Verified`, made by passing checks or by the student confirming.
- Citation and consistency checks are exact-match. The groundedness check is a DRAFT word-overlap heuristic until Part 2.14.
- Untrusted text is an `UntrustedText`; `PromptGuard` delimits it and removes markup and instruction-like lines. That is risk reduction, not a security boundary.
- Metrics are in-memory counts per model and prompt version.
Consequences: no release threshold for the metrics exists yet (set with the evaluation harness). The other provider interfaces have no implementation; their contracts may need changes when the first one is written.
Links: `core/ai-api/`, `core/reliability/`, `docs/architecture/INTERFACES.md`, D-012, D-015.

## D-026 - Choosing the accelerator
Date: 2026-12-23 | Status: accepted | Part: 2.8
Decision:
- `AcceleratedLoader` (`core/modelmanager`) tries CPU and GPU on the first load, keeps the GPU only if it answers correctly and is more than 1.2 times as fast, and remembers the result per system build and runtime version. CPU is always the fallback.
- An accelerator is recorded before it is tried, so a crash rules it out. NPU is not offered (no vendor libraries).
- Qwen3 0.6B now lists CPU and GPU; `ai/litert` declares the two optional GPU libraries.
Consequences: the first load takes longer. A GPU that silently runs on the CPU cannot be detected in the app; the speed margin makes it unlikely to be chosen. A process killed for another reason during a trial also rules that accelerator out until the next update. The 1.2 margin is DRAFT.
Links: `core/modelmanager/`, `docs/devices/ACCELERATION.md`, D-020.

## D-027 - Model manager: bundled catalogue, file import only, versions on disk
Date: 2026-12-23 | Status: accepted | Part: 2.9
Context: T2.9.1 to T2.9.6. D-018 forbids network access, so T2.9.2 (download service) is replaced by import from a file; Wi-Fi-only and network resume do not apply.
Decision:
- The catalogue is `model_catalog.json` inside the app, covered by the app's signature. A file is accepted only if size and SHA-256 match a listed version. This settles the plan's catalogue-hosting gate: nothing is hosted.
- Files live at `models/<id>/<version>/`. What is installed is read from disk; licence acceptance and the chosen version are small marker files, not database tables.
- An import cut off by an error or a killed process resumes when the same file is picked again; a cancelled one is discarded. It runs in an app-wide scope, not WorkManager.
- A new version is installed beside the old one, which stays until removed, so the student can switch back.
Consequences: a new model or version needs an app update. Removing and rolling back act on installed versions only.
Links: `core/modelmanager/`, `core/model/src/main/resources/model_catalog.json`, D-021.

## D-028 - Benchmark harness; provisional default model and context
Date: 2026-12-23 | Status: accepted, provisional | Part: 2.10
Context: T2.10.4. No tablet (D-010) and only one model in the app's format (D-021).
Decision: Qwen3 0.6B with a 2048-token context stays the default on every tier. The feature matrix stays DRAFT and `deviceTierMatrix` stays 0.0.0.
Evidence (EMULATOR-ONLY): 2048 and 4096 gave the same rough scores and speed, so there is no reason yet to spend memory on the longer one. Peak resident memory was 1.9 to 2.4 GB, the higher figure on the first load after install, which puts 4 GB devices at risk. It said "I do not know" for 6 of 8 unanswerable questions, below the 0.90 target (Q3), so abstention must come from retrieval.
Consequences: run the harness on each tier device (Q-024) and then fix matrix cells and defaults.
Links: `docs/eval-results/stage2-benchmark/REPORT.md`, `benchmark/`.

## D-029 - PDF text for the first slice: PdfBox-Android (interim)
Date: 2026-12-23 | Status: accepted, interim | Part: 2.11
Context: T2.11.2 names the library chosen in SPIKE-B, but SPIKE-B has not run (real documents missing, HG-0-4-1). The platform `PdfRenderer` gives no text on all supported versions.
Decision: `com.tom-roush:pdfbox-android` 2.0.27.0 (Apache-2.0, pure Java), behind `PdfTextExtractor`. Limits: 100 MB and 2000 pages. Imports run in an app-wide scope; the resumable pipeline with document versions is Part 3.1.
Consequences: the app package grows (fonts and BouncyCastle for protected files). BouncyCastle contains permissive TLS trust managers that lint rejects; `lint.xml` exempts that library only from the check, and without the INTERNET permission the code cannot be used on a connection. Reading order, tables, equations and scans are untested; SPIKE-B may replace the library.
Links: `core/ingestion/`, `docs/spikes/SPIKE-B.md`.

## D-030 - Keyword search for the first slice: FTS5 over page-and-heading chunks
Date: 2026-12-23 | Status: accepted | Part: 2.12
Context: Part 2.12 needs chunks with page numbers and ranked keyword search. Room cannot declare FTS5 tables, and the platform SQLite lacks FTS5 on the emulator image.
Decision: chunks of up to 1200 characters, never crossing a page, no overlap, headings guessed from the line alone. An external-content FTS5 table (`porter unicode61 remove_diacritics 2`) in the bundled SQLite, kept in step by triggers. Typed words are alternatives ranked by bm25 (headings count double); quoted text is a phrase; English question words are ignored. No fallback engine is needed because SQLite ships inside the app.
Result (EMULATOR-ONLY, `KeywordSearchTest`): on `seed-retrieval` v1 with one passage per page, the right page came first for 93 of 100 answerable questions and in the top three for 100. This is optimistic: 50 short synthetic passages and questions written from them.
Consequences: stemming is English only; symbols and notation (x2 against x²) are not folded. Part 3.4 replaces the chunker with layout-aware chunking.
Links: `core/retrieval/`, `core/ingestion/.../Chunker.kt`.

## D-031 - Search by meaning: MiniLM on ONNX Runtime, imported as a file, hybrid with keywords
Date: 2026-12-23 | Status: accepted, DRAFT values | Part: 2.13
Context: Part 2.13 needs the shortlisted embedding model (D-017) behind `EmbeddingProvider`, stored vectors and a chosen retrieval path.
Decision: `com.microsoft.onnxruntime:onnxruntime-android` 1.32.0 (MIT). The model is a second catalogue entry (purpose SEARCH), imported through "AI models" like the language model (D-018); only its vocabulary ships in the app. Vectors are int8 blobs with a flat scan (`VectorIndex`). Search merges keyword and vector ranks; without the model, or for a quoted phrase, it is keyword only. Chunks cut to 500 characters (was 1200, D-030). Meaning-only matches need similarity 0.25.
Result: `docs/eval-results/stage2-retrieval/REPORT.md`.
Consequences: the app package grows (ONNX Runtime native code for each processor type). The model holds its own memory and is released when the library screen is left; it is not yet under the lifecycle owner of D-026 (about 67 MB measured on the emulator). Mixed-topic chunks can miss a differently worded question; layout-aware chunking (Part 3.4) and the reranker are the follow-ups.
Links: `ai/embedding/`, `core/retrieval/`.

## D-032 - Grounded answers: example-shaped prompt, checked citations, no constrained decoding
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 2.14
Context: Part 2.14 needs answers from the student's files only, with verified citations and a clear "not found". With LiteRT-LM constrained decoding, Qwen3 0.6B returned `", "` and `notFound: true` to every question. The same setting was on in the 2.10 benchmark, whose "schema-valid" structured replies include values that are only punctuation.
Decision: `grounded-answer@0` shows an example reply; `PromptSpec.shapeInPrompt` sends it without constraint and `StructuredGenerator` validates it. `GroundedAnswerer`: no matching passage means the model is not asked; a citation must name a supplied passage and any quote must be in it; at least half the longer words of the answer must come from the cited passages; otherwise nothing is shown but the passages.
Result (EMULATOR-ONLY): `docs/eval-results/stage2-grounded/REPORT.md`.
Consequences: other structured calls (session summaries, repair) still use constrained decoding and need the same check. The word-overlap test catches answers from memory, not subtle errors, and would reject a correct answer worded very differently from the source.
Follow-up (2026-12-23): the LiteRT provider now reports no constrained decoding, so no feature constrains this model. The conversation summary sends its shape in the prompt and rejects a summary without words. `check.ps1` passes. EMULATOR-ONLY: four seeded conversations got readable summaries (`StructuredReplyTest`); one claimed the student had found the roots of an equation when they had not. The 20 structured benchmark prompts, with the schema only in words, gave 9 replies of the right shape and 11 that copied the schema back. So a new structured prompt for this model needs an example reply (`shapeInPrompt`), not just the schema.
Links: `core/retrieval/`, `core/reliability/`.

## D-033 - Reader with chat: unchecked drafts, platform page drawing, PdfBox passage marking
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 2.15
Context: the plan asks for a streamed answer, but a reply can only be checked once it is complete.
Decision: the answer is streamed as a draft labelled "not yet checked against your file" and replaced by the checked result; a draft that fails, or is stopped, is removed. Pages are drawn by the platform `PdfRenderer`. The cited passage is located with the same PdfBox text reader that made the chunks, ignoring spaces. Each question is answered on its own from the open file. Narrow windows show the page or the chat, not the bottom sheet of the UX spec.
Alternative: show nothing until checked (safer, no streaming).
Consequences: a student can briefly read text that is then withdrawn. No zoom, thumbnails or text selection yet (Parts 4.3, 4.5); the chat is not saved; rotated PDF pages have not been tried.
Links: `feature/reader/`, `core/ingestion/`.

## D-034 - Precise int8 arithmetic for the search model
Date: 2026-12-23 | Status: accepted | Part: 2.16
Context: on the x86_64 emulator (AVX2, no VNNI) the app's vectors matched the reference at only 0.988 to 0.993 and `RetrievalComparisonTest` failed. Part 2.13 had recorded 1.000; why that run differed is not known.
Decision: set the ONNX Runtime option `session.x64quantprecision=1`. With it the match is 1.000 and the Part 2.13 retrieval numbers reproduce.
Consequences: slightly slower embedding on x86. The option is for x86 only, so ARM tablets should be unaffected (not measured: Q-027). Vectors already stored on an x86 emulator are not rebuilt.
Links: `ai/embedding/`.

## D-035 - What the slice changes in later parts
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 2.16
Context: `docs/slice/FINDINGS.md`. Evidence is an emulator, seed material and a walkthrough by the agent, not students.
Decision: add these to the named parts. Chunk size (500 characters), retrieval depth, prompt and model stay as they are until measured on real textbooks.
- 3.4: chunks small enough that a highlight marks a passage, not most of a page; tune on real textbooks.
- 3.7: route page-number and "this document" questions to the document structure, not to similarity search.
- 3.9: fewer false refusals on reworded questions; answers must keep the key value or formula; reconsider showing the unchecked draft.
- 5.1: "summarise this" needs the broad-task path; in the slice it is refused.
- 5.7: follow-up questions need the previous turns.
- Stage 6: calculations with the student's own numbers are withheld until verified maths exists; say so to the student.
Alternative: fix them in the slice (rejected: the slice exists to find them).
Links: `AI_BUILD_PLAN.md`, `docs/slice/FINDINGS.md`.

## D-036 - Import pipeline: resumable jobs, versions, one reader PDF for every type, camera scan without new libraries
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 3.1
Context: Part 3.1 asks for resumable import of PDFs, pictures, text, Office files and camera scans, offline (D-018).
Decision:
- One WorkManager work per document runs the steps of T3.1.1; the next step and the page reached are saved in `index_job`, so it resumes after a kill. A step that kills the process three times in a row ends as a failure. Detect and Structure do no work yet (Parts 3.2, 3.3); the word index follows the chunk table by itself.
- A changed file is brought in with "Replace with a newer file" on the document. Pages are kept per version; the earlier version stays until the new one succeeds, then its pages and file are deleted. The whole file is read again, but chunks that did not change keep their id and vector.
- Text, Markdown, Word (.docx), slides (.pptx) and pictures get a derived PDF, page for page, so the reader and citations need no second code path. Word and slides give text only (no pictures, tables or layout). Old .doc and .ppt are refused.
- Scanning uses the device's camera app (no camera permission, no CameraX). The page is guessed as the largest bright area, the student moves the corners, and Android's own perspective transform straightens it. No ML Kit (D-018).
- Pictures and scans have no text until OCR (Part 3.2).
Alternatives: a foreground service for long imports (not used: Android may stop long work and restart it, and the job then continues; not tried on hardware); CameraX with OpenCV (large dependencies); separate viewers per file type.
Consequences: database version 6. Pages are keyed by document and version, and versions by document, which differs from the draft data model.
Links: `core/ingestion/`, `core/database/`, `feature/library/`.

## D-037 - Reading scans: PP-OCRv5 mobile on ONNX Runtime, decided page by page
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 3.2
Context: pictures and scanned pages had no text (D-036). D-017 chose PaddleOCR models; the 1.7 host test lost word spaces on degraded pages.
Decision:
- Models: `PP-OCRv5_mobile_det` (4.8 MB) and `en_PP-OCRv5_mobile_rec` (7.8 MB), PaddlePaddle's own ONNX exports, Apache-2.0, two catalogue entries imported by the student (D-018). Owner approved the download on 2026-12-23. Only the character list ships. English only (D-004).
- A PDF page is recognised when it has no letters, garbled characters, or under 25 letters and pictures over 20% of it; pictures always. The longer text wins. Other file types are never recognised.
- Before recognition: page drawn at 2000 px on the long side, deskewed (up to 5 degrees), contrast stretched. Detection at 960 px. Post-processing is our own (upright boxes, no OpenCV).
- Pages with OCR confidence under 0.95, or with a picture that could not be read, are flagged in the list and the reader. On the seed pages every page with over 3% character errors scored 0.94 or lower; the threshold was set on those same pages and is not validated on real scans.
- Formulas and tables are stored as page blocks (box, best-effort text; table rows and tab-separated cells). The crop is cut from the stored original when needed, so no image is saved. Nothing uses the blocks yet.
- Column order for recognised pages comes from box positions; PDF text keeps the file's own order. Running headers and footers are left out of search only.
- A document with unread pages offers "Read scans", which builds a new version from the stored file.
Alternatives: ML Kit (not used, D-018); Tesseract (not tested); Chinese-and-English recogniser (lost spaces in 1.7); bundling the models in the APK (against D-018).
Consequences: database version 7, parser 2.0.0, model catalogue 1.2.0. No handwriting, no formulas as formulas, no text from pictures inside Word or slides.
Links: `ai/ocr/`, `core/ingestion/`, `docs/eval-results/stage3-ocr/`.

## D-038 - Document structure by rules, kept as derived files
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 3.3
Context: the plan asks for a section tree, page blocks and extracted definitions, formulas and key terms, with model help optional.
Decision:
- Headings come from the first of: the PDF's bookmarks; a contents page whose titles are found again on later pages; the look of the lines (size, weight where bold is rare, numbering, Markdown or Word heading level, slide title). Text with no styles (scans, plain text) uses numbering and the existing title guess.
- Paragraphs, lists, captions, definitions, callouts, tables and formulas are told apart by rules. No model is used, so nothing is marked AI-derived; the producer is `rules@1`.
- Kept as `structure.json` (sections, elements) and `document_summary.json` (definitions, formulas, key terms) beside each version. No database table: both can be rebuilt, and nothing queries across documents yet. No written summary is produced; that needs a model and is left to a later part.
- Files imported earlier get their structure when first opened. The reader has a Contents menu.
Alternatives: a `DocumentSection` table now (nothing needs it before 3.4); model-assisted classification (optional in the plan; slow on device and unmeasured).
Consequences: parser 3.0.0 (Word heading levels and slide titles). Chunking is unchanged; Part 3.4 takes its parents from the elements. Figures are found by their captions only.
Links: `core/ingestion/`, `docs/eval-results/stage3-structure/`.

## D-039 - Chunks follow the document structure, 64 tokens, no overlap
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 3.4
Context: the plan asks for chunks cut by section and block, sized in the search model's tokens, tuned on the retrieval set, with stable ids and the text around them available. D-035 asks that a highlight mark a passage.
Decision:
- Chunks are built from the elements of D-038 and never cross a page or a section. Neighbouring blocks are packed to 64 tokens (the search model's tokenizer). A definition keeps its explanation, a formula its surrounding text, a caption its table and a lead-in ending in ":" what it introduces, up to 128 tokens. Long paragraphs are cut between sentences, lists and code between lines, tables between rows with the header repeated. A heading with nothing under it becomes its own chunk. Fenced code is a new block type (`rules@2`).
- Each chunk stores its id (document, page, section path, text), version, section id and path, block type, confidence, previous and next ids, parser and chunker versions and a content hash. The embedding model and version stay with the vector. A chunk is on one page, so start and end page are both `page`.
- `ChunkContext` gives a chunk's neighbours and its section. Nothing calls it yet; context assembly is Part 3.7.
- Files chunked by another version are cut again when the library is opened; unchanged text keeps its vector.
- No overlap: overlap of 0 and 1 sentence measured the same.
Result (EMULATOR-ONLY, `docs/eval-results/stage3-chunking/`): hybrid first-place hits 0.98 against 0.92 for the old 500-character chunker; keyword 0.93 against 0.91.
Limits: the seed passages average about 40 tokens, so the set favours a size that holds one of them, and it cannot tell overlap settings apart. Textbook paragraphs are often longer and will be cut at 64 tokens. Re-tune on real textbooks.
Consequences: db schema 8, chunking config 3.0.0. The model gets four smaller passages than before on real files; `GroundedAnswerTest` already used one seed passage per chunk, so its results are unaffected.

## D-040 - Embedding in production: one model at a time, put off when hot or low, rebuilt on model change
Date: 2026-12-23 | Status: accepted, DRAFT values | Part: 3.5
Context: Part 2.13 already runs MiniLM offline (D-031). The plan adds batching, scheduling beside the language model, metadata, a rebuild plan, throughput and language behaviour.
Decision:
- Vectors are made 8 chunks to a turn and saved as they go, but one text per model run. A padded run of 8 was about 11% faster and gave different vectors (cosine to single as low as 0.989), because int8 ranges are worked out per tensor.
- The embedding model waits while the language model loads or replies (`ScheduledEmbeddingProvider`). Both may be in memory; that they can run at once has not been measured on a device. It is released on memory pressure.
- Indexing stops between batches when the device is severely hot, or when it is not charging and is in power saving or at 15% battery or less. WorkManager continues it when the battery is not low. Questions are still embedded.
- `embedding_set` (db 9) records model id, version, dimensions, normalisation and first use per vector set. A vector's set is `id@version` of the installed file.
- Rebuild on model change: every chunk lacks a vector under the new key, so all are made again; the old set is removed only when the new one is complete. Until then meaning search covers only what is done, and keyword search covers everything.
Result (EMULATOR-ONLY, `docs/eval-results/stage3-embedding/`): about 85 to 90 chunks a second at 41 tokens, first use about half a second, offline.
Language (D-004, English only): 4 questions each. French and Spanish found the right English document 4 of 4 but with low similarity (about 0.33, floor 0.25); Hindi 0 of 4, below the floor. Other languages stay unsupported.
Consequences: a question can wait for one batch of indexing; indexing waits for a whole reply. Speed per device tier is not known (Q-033). The catalogue has one search model version, so a real model swap has only been tested with stand-ins.
Links: `core/modelmanager/`, `core/retrieval/`.

## D-041 - Search indexes: kept in the database, checked at start, filtered, read in pages
Date: 2026-12-23 | Status: accepted | Part: 3.6
Context: the plan asks for persisted, filtered full-text and vector indexes with a lifecycle: checks, rebuild and no orphans.
Decision:
- Vectors stay as rows beside their chunks (D-031), so they are saved in the same transactions and deleted with them. Search reads them 500 at a time and keeps the closest. No separate index file.
- `SearchFilter` limits both searches by documents, chapter (section path), pages and block type. A folder or subject is a set of documents. Every chunk is the student's original file, so a source label filter waits for notes (Part 4).
- When the app starts, `IndexKeeper` runs the word index's own integrity check against the chunks and rebuilds it if that fails, and drops vectors with a wrong checksum or size or no chunk; they are made again. A search that meets a damaged index rebuilds it and answers. `rebuildAll` remakes both.
- A new file is ready only after the word index checks sound. Chunks of a version still being imported are not searched, so a file being replaced returns nothing between cutting and completion.
- Chunks of a file being imported are now embedded during its import, not only when a screen is next opened.
Consequences: db schema 10 (drops stored vectors once; they are remade), vector index 2.0.0. Filters have no screen yet (Parts 3.7, 4.2). The start-up check reads the whole index; its cost on a large library is not measured. Damage to the database file itself is not covered.
Links: `core/database/`, `core/retrieval/`.

## D-042 - Retrieval: questions routed by rules; reranker off
Date: 2026-12-23 | Status: accepted, DRAFT | Part: 3.7
Context: the plan asks for a query router, hybrid retrieval, rewriting and reranking only where measured to help, and a retrieval scope. D-035 asks that page and "this document" questions use the document's structure.
Decision:
- `QueryRouter` sorts a question by fixed rules; no model is asked. `RoutedRetriever` then reads the page, the start of each section, a count, or searches. Keyword and vector search run in parallel and are merged by rank as before.
- Comparisons are searched side by side. Multi-part questions are searched once: splitting them showed no gain.
- Page and whole-document questions are reworded for the model. Without this it answered none of 12; with it 7 of 12.
- Questions about the student's mistakes, tests or revision are told that these are not recorded yet (Stages 5, 10).
- `RetrievalScope` is the whole library or a set of documents; with several, one document takes at most 2 places before the others. Folders are sets of documents (Part 4.2).
- Reranker stays off: on the seed set dense search alone already had recall@1 1.00, and a reranker added about 70 ms on the host (`docs/models/SPECIALIZED.md`).
Measured (emulator, EMULATOR-ONLY, passages of seed-docs; share of answering passages among 4; keyword / vector / hybrid / routed):
- comparison (8): 0.88 / 0.88 / 0.94 / 1.00; multi-part (6): 1.00 / 0.92 / 1.00 / 1.00; exact (8), definition (8), concept (5): 1.00 for all four.
- ms per question, hybrid / routed: comparison 41 / 76; others 22 to 32 / 31 to 43.
- On the 100-question gold set hybrid (recall@1 0.98) does not beat vector search (1.00): the questions are short rewordings of 50 passages, which dense search handles alone. Hybrid is kept: it found more than vector search on comparisons and multi-part questions.
- Routing: all 55 labelled questions of `seed-routes/v1` take their route. The same agent wrote the rules and the questions, so this is not evidence about students' phrasing.
Consequences: the sets are small, synthetic and easy. A summary rests on 8 short passages, so it covers only part of a long file. Page questions worded "Explain page 5" were all withheld (3 of 3).
Links: `core/retrieval/`, `datasets/seed-routes/`.

## D-043 - Context assembly: what goes to the model, and how much
Date: 2026-12-24 | Status: accepted, DRAFT | Part: 3.8
Context: the plan asks for a deterministic `ContextPackage` with deduplication, expansion, a token budget, labels and citation ids.
Decision:
- `ContextAssembler` takes passages in retrieval's order, drops repeats and (when there is better) text the recogniser was unsure of, fits them to the loaded model's window counted with its tokenizer, and labels and numbers them. 640 tokens are kept free: 384 for the answer, 256 for a retry.
- Only the best passage is widened, with the chunks next to it on the same page and section, under its section heading.
- Irrelevant passages are left to retrieval (the similarity floor and the number of passages); no second threshold.
- A summary is used only beside the student's own text. Nothing makes summaries yet, so every item is `ORIGINAL`; the label is not yet written into the prompt.
- Prerequisites, memories, session summary, preferences and teaching mode have no source yet (Stages 5, 10). Conversation reserve is zero while each chat question stands alone (5.7).
Measured (emulator, EMULATOR-ONLY, Qwen3 0.6B, seed passages cut into one chunk per sentence; 30 answerable + 20 unanswerable):
| Widened | Answered | Citing the right page | Unanswerable answered |
|---|---|---|---|
| none | 21 | 19 | 0 |
| best 2 | 19 | 18 | 0 |
| best 1 (kept) | 20 | 19 | 0 |
Consequences: widening showed no gain here; these questions are answered by one sentence, so the set cannot show its use for answers spread over several. Re-measure on real textbooks, and remove it if it still gains nothing.
Links: `core/retrieval/`, `core/model/ContextPackage.kt`.

## D-044 - Grounded answers: what is shown, and what is taken out
Date: 2026-12-24 | Status: accepted, DRAFT | Part: 3.9
Context: the plan asks for source wording apart from AI explanation, checked citations, abstention, conflicts and a passage inspector. D-035 asks for fewer false refusals, answers that keep the value, and a rethink of the unchecked draft.
Decision:
- Prompt `grounded-answer@1`. The model explains and names its sources; the quotation shown under the answer is the file's own sentence, picked by the app, so it cannot be misquoted.
- A sentence is taken out when under half its longer words are in the cited passages, when it has a number that is in neither them nor the question, or names a page not cited. Unknown citation ids are dropped. The student is told when a part was left out.
- Two passages that use the same words and differ in a number or a "not" are shown as a disagreement, both cited, without asking the model.
- The unchecked draft is no longer shown (replaces that part of D-033); the chat shows that it is working.
- "Not found" says what happened: nothing matched, nothing found in the passages searched, or the reply could not be checked. Every result can list the passages searched.
Alternative: ask the model for quotes and for conflicts (not used: a 0.6B model withheld or misquoted too often to rely on).
Measured (emulator, EMULATOR-ONLY, Qwen3 0.6B, seed passages one chunk per sentence; `docs/eval-results/stage3-grounded/`), before (D-043) and after:
| Measure | Before | After |
|---|---|---|
| 30 seed questions answered | 20 | 25 |
| Of those, citing the right page | 19 | 25 |
| 20 unanswerable questions answered anyway | 0 | 1 |
| of the rest: "not found" / withheld | 15 / 5 | 7 / 12 |
- Q2 (citation correctness, by right page): 25 of 25 seed, 6 of 7 reworded. Q3 (abstention): 19 of 20. Both meet the targets on this set.
- 10 reworded questions (`seed-grounded/v1`): 7 answered, 3 withheld. One answer was about the wrong thing (a catalyst, for acceleration).
- `seed-conflicts/v1`: 18 of 20 pairs judged as labelled, no false warning; the 2 missed are disagreements in other words.
Consequences: the sets are small, synthetic and written by the agent; the conflict rule was adjusted on its set. The checks catch invented values and other subjects, not a wrong statement built from the file's words, and can drop a correct computed value (Stage 6). The one answer to an unanswerable question was a true sentence of the file that did not answer it.
Links: `core/retrieval/`, `feature/reader/`, `datasets/seed-grounded/`, `datasets/seed-conflicts/`.

## D-045 - Retrieval evaluation suite: what runs where, and when it runs again
Date: 2026-12-24 | Status: accepted | Part: 3.10
Context: the plan asks for a baseline that any change to parser, chunker, embedder or retriever re-runs by itself. Only the device runs the real ones.
Decision:
- `tools/eval_full.py` imports `datasets/seed-library` (Markdown, Word, PDF, slides, text, camera picture) through the app's own pipeline on an emulator or phone, searches and answers, and the harness scores the recorded predictions against the stored baseline (component `device-replay`).
- The change gate is a fingerprint of the parser, chunker, embedder, retriever, prompt, versions, gold sets and scoring code, not the version numbers, which a change can forget to bump. When it differs, `tools/check.ps1` runs the full evaluation; it is stored again only after a run that passed.
- `check.ps1` always runs the fast part: BM25 on seed-retrieval against its baseline. Routing and conflict rules are covered by their unit tests.
- A cited passage is replaced when the answer is said word for word in another one given to the model and not in the cited one.
Measured (emulator, EMULATOR-ONLY, `docs/eval-results/stage3-suite/`): recall@5 1.00, MRR 0.98; cited passage right in every answer given (Q2); 20/20 unanswerable questions refused (Q3); answered 27/30 seed, 9/10 reworded, 8/10 two-file. Search p50 11 ms, answer p50 16 s, peak memory 2.3 GB, database 225 KB, files 684 KB.
Consequences: a change to these folders costs about 25 minutes and needs the models in `~/gru-models`. Two-file questions are mostly answered in half (`citation_coverage` 0.56), for Stage 4 and later. The automatic groundedness score passed one false statement (`stage3-suite/self-review.md`). The citation rule was written after seeing these questions, so its 1.00 is not an independent measure. English only (D-004). All sets are small, synthetic and unreviewed.
Links: `tools/eval_full.py`, `tools/eval_fingerprint.py`, `docs/eval/HOWTO.md`.

## D-046 - Dashboard, and the reading place
Date: 2026-12-24 | Status: accepted | Part: 4.1
Context: the dashboard has to show "continue studying" from real data, and nothing recorded where the student was. The plan asks for Room Flows.
Decision:
- `feature/dashboard` is the start screen and replaces the placeholder. It follows documents, import jobs and reading places through `LibraryFeed` (Room Flows), and models and indexing through their existing flows. Goals, revision and tests say they are not available yet (Stages 7 and 10).
- One row per document holds the page at the top of the reader and when it was open (dbSchema 11.0.0). The reader goes back to it. Part 4.3 extends this with scroll position, time and bookmarks.
- Screenshot tests draw the screen at portrait and landscape sizes, check the layout and keep a picture to look at. No pixel comparison: that needs another library and stored images per device.
Consequences: the change gate (D-045) covers `core/database`, so this part re-ran the full evaluation.
Links: `feature/dashboard/`, `core/database/LibraryFeed.kt`.

## D-047 - Library folders, deletion, export and question scope
Date: 2026-12-24 | Status: accepted | Part: 4.2
Context: the plan asks for folders, subjects, tags, archive, clean deletion, search, export and a choice of which files questions may use.
Decision:
- Folders, filing and tags are their own tables (dbSchema 12.0.0); documents are not rewritten when filed or moved. Removing a folder moves its contents up one level and deletes no file.
- A file is used in questions unless it, or a folder above it, is switched off, or it is archived. The reader asks about the open file unless "Chosen files" is picked. A citation into another file opens that file at the page, without highlighting.
- Deleting a document removes its rows in one transaction, then its files; folders left by a killed process are swept at start.
- Export writes a zip to a place the student picks: originals, extracted text, structure and filing. Notes and learning data join it when they exist.
- The list reads 50 documents at a time.
Limits: no conversation history, notes or flashcards exist yet, so the parts of docs/data/DELETION.md about them are not built. Archived files still show in search when "Archived" is on.

## D-048 - Reader: selection model, scans, zoom and place
Date: 2026-12-24 | Status: accepted | Part: 4.3
Context: the plan asks for selection with exact source coordinates on PDFs, scans, pictures and text files, sharp zoom in bounded memory, and resume. The platform renderer draws pictures only and nothing kept where recognised words were.
Decision:
- Every file type is read through its reader PDF, so there is one selection model (`PageText`): characters with boxes. PDF text comes from PdfBox when needed. Recognised pages keep their lines and boxes as `LINE` page blocks, turned back from the straightened copy to the page as printed. Letters on a recognised line get equal shares of its width, so a word box on a scan is an estimate.
- A selection is a `SourceRef` with page, character range in the stored page text (null when it cannot be lined up), one box per line and the chunk positions.
- Zoom draws 512 px tiles of what is on screen over the fit-width picture; pictures and tiles share a cache of at most 48 MB. No new library.
- dbSchema 13.0.0 adds scroll position and reading time to the reading place, and bookmarks. Bookmarks go into the export.
- In-document search counts matches in stored page text; a library search hit opens the file with the same search.
Limits: scans imported before this part have no saved lines and must be added again to be selectable. Selection stays within one page. Pages with a /Rotate entry were not tested.
Measured (emulator, EMULATOR-ONLY): 300 text pages drawn at 1600 px, two runs gave p50 37 and 38 ms, p95 44 and 90 ms, max 56 and 129 ms; memory grew 24 MB across 100 jumps and 40 tiles. This times drawing the page, not the screen update.
Evaluation (EMULATOR-ONLY, this PC): the suite is below the stored baseline both for the last commit without this part (citation 26/27, unanswerable refused 18/20, abstention 0.90) and with it (26/27, 19/20); answers differ in one unanswerable question only, plus a few ranked lists. The stored baseline was left as it was, and the owner chose to mark the part done and look at the gap later. `mechanics.pdf` had never been committed (`.gitignore`); it is regenerated, matches the manifest checksum and is now allowed.
Links: `feature/reader/`, `core/ingestion/PageText.kt`, `core/ingestion/Straighten.kt`.

## D-049 - Highlights, notes and how they follow a new version of a file
Date: 2026-12-24 | Part: 4.4 | Status: accepted
- An annotation (highlight, underline or note) holds document, version, page, colour, one box per line as fractions of the page, the words, up to 32 characters either side, and the note. It is kept in the database (dbSchema 14.0.0); the PDF is never written to. Bookmarks stay in their own table.
- When a file becomes a new version (replaced or read again), each annotation is looked for by its words; the best place is chosen by the text around it, then page, then position. It is accepted only if the surrounding text agrees or the words are long (24 non-space characters or more). Otherwise it is left as it was and listed as not found: its version stays behind the document's, so no separate flag is stored. Nothing is deleted or moved on a guess.
- "Ask about this" attaches the marked words to one question: they are added to the search and named to the model.
- The export lists annotations in `details.json`.
Carried to 4.6: links from annotations to notebook pages (T4.4.4), because notebooks do not exist yet. Each annotation has a stable id for that.
Limits: selection, so also a highlight, stays within one page. Bookmarks keep their page number and do not follow moved text. A short word whose surroundings were rewritten is reported as not found. Pages with a /Rotate entry were not tested. "Ask about this" was checked by unit tests and on screen up to sending, not with a model in the app.
Evaluation (EMULATOR-ONLY, this PC): all three sets pass the stored baseline (seed-grounded: citation 1.0, abstention 0.90; seed-retrieval: unanswerable refused 1.0). The gap recorded in D-048 did not show; why was not investigated. The baseline numbers were not changed.
Links: `core/ingestion/Reanchoring.kt`, `core/database/Annotations.kt`, `feature/reader/ReaderAnnotations.kt`.

## D-050 - Selection toolbar, study actions and the chat sheet
Date: 2026-12-24 | Part: 4.5 | Status: accepted
- The toolbar floats above the selected words, below them when there is no room, without moving the page (UX spec 5.1). Explain, Expand, Shorten, Ask AI, Test, Visualize; marking, copying and clearing are under "More". Under 600 dp of reading width only the first three actions are on the bar.
- Choosing an action makes an `ActionRequest` (words, source, up to 400 characters of the page on each side, heading, teaching mode, language, preferences) and hands it to `ActionDispatcher`. Until Part 5.1 the reader's `ChatDispatcher` uses its chat: Explain, Expand and Shorten ask the model about the words, searching for the words alone; Ask AI attaches them to a typed question.
- Test and Visualize make their request but answer "not built yet": their services are Stages 7 and 9, and the model is not asked to improvise them.
- Teaching mode is empty and preferences are none until Stage 5 offers them.
- A narrow window has the chat as a sheet under the page with three heights (title line, half, full), by drag or button. An action opens it at half and scrolls to the words.
- Keyboard: the shortcuts of UX spec 6.3 that the reader has (Ctrl+E, Ctrl+Shift+E, Ctrl+Shift+S, Ctrl+K, Ctrl+T, Ctrl+F, Ctrl+B, Esc).
Not done here: "save to notebook" (T4.5.3) waits for notebooks (4.6). Replies are not streamed: nothing is shown before it is checked (D-044).
Limits: only the first 300 characters of a selection are sent, and the turn says so. A selection stays within one page. The toolbar was not tried on a real scan or with a physical keyboard.
Tried with Qwen3 0.6B (EMULATOR-ONLY, one run, three made-up passages, UNREVIEWED): 17 of 18 Explain, Expand and Shorten requests were answered and one was withheld as unverified. Expand often added little or nothing, Shorten sometimes returned the passage unchanged, and shortening "F = ma" returned it. Better instructions belong to Part 5.
Links: `core/model/ActionRequest.kt`, `feature/reader/ReaderActions.kt`, `SelectionToolbar.kt`, `ChatSheet.kt`.

## D-051 - Notebooks: storage, autosave and what may be typed into
Date: 2026-12-24 | Part: 4.6 | Status: accepted
- Database version 15: `notebook`, `note_page`, `note_block`, `note_snapshot`. Notebooks are filed in the library's folders; removing a folder moves its notebooks up.
- A page is a list of blocks: the student's text and pictures, excerpts from a file, and AI notes. Excerpts and AI notes are titled boxes that cannot be typed into. Ink (4.7) and diagrams (Stage 9) add kinds.
- A link from a block holds the file, page and annotation. Removing the file keeps the block and shows "Source removed" (docs/data/DELETION.md).
- Autosave: each keystroke goes at once to a small journal file in `core/storage` (atomic replace, not synced); the database is written after one quiet second and on pause or stop; what is left in the journal is written when notebooks are next opened. A killed app loses nothing; a power cut may lose what was typed since the last database write.
- Versions: a page is kept as it was when opened, before a block is removed and before a restore. The last ten distinct ones are kept.
- Export: a PDF, or a zip of `notebook.json` and the pictures. PNG and stroke export come with ink (T4.7.5).
- "Save to notebook" (T4.5.3) is on selected words, highlights and checked chat answers; it adds to the notebook's last page.
- Search matches page titles and block text as typed (ignoring case for English letters only). Handwriting is searched once it is recognised (Stage 8).
Limits: versions cover blocks, not the title or paper; reopening a changed page often can push older versions out; removing a picture block keeps its file until the notebook is deleted; a link opens the file at the page without marking the words; "Export all" in the library includes notebooks (their text, pictures and source page), an export of chosen files does not.
Links: `core/database/Notebooks.kt`, `NoteBlocks.kt`, `core/storage/NoteJournal.kt`, `feature/notebook`.

## D-052 - Handwriting: a drawing block, its own stroke file, and no ink library
Date: 2026-12-24 | Part: 4.7 | Status: accepted
- Handwriting is a block on a notebook page (`INK`): a sheet 1000 units wide, an A4 height to start and longer on request (at most 20). It opens full screen. Ink therefore never drifts when text above it changes. No database change: the block row indexes the file.
- Drawn with a Compose canvas and `MotionEvent`s with unbuffered dispatch. Not used: Jetpack Ink and front-buffer rendering. Both add a dependency and their gain cannot be measured without a stylus tablet; SPIKE-C (Q-004) decides whether to change. The stroke file is ours either way.
- Stroke file, version 1 (`core/model/Ink.kt`): each stroke has tool, colour, width, start time and points with x, y, pressure, tilt and time, as exact floats. Written whole and atomically after every change, one write at a time.
- The first change of a sitting goes to a new file and the page is snapshotted first, so earlier page versions keep their ink. Old files stay until the notebook is deleted.
- A pen always writes; fingers move and zoom unless "Finger writes" is on (on by default only where no stylus is reported). While the pen is down other touches are ignored, and a touch the system marks as accidental is dropped. The pen's eraser end or held button erases.
- Export: PNG and SVG of one drawing; the notebook PDF draws the lines as lines; data exports hold the stroke file (and SVG from the notebook screen).
Limits: latency, writing feel, palm rejection and tilt were not tried on hardware; tilt is stored and not drawn. No hover cursor or double-tap toggle. Selection takes whole strokes, to move or delete. Undo lasts one sitting. Handwriting is not searched or read (Stage 8); strokes are only grouped into lines. Very large drawings were not measured.

## D-053 - Split screen: the app joins the screens, and layout follows window width
Date: 2026-12-24 | Part: 4.8 | Status: accepted
- From 600 dp wide: reader beside a panel (tutor, notes, or the place kept for diagrams) with a draggable divider; a notebook page beside the tutor. Narrower: the panel is a sheet under the page, the tutor under the notebook page.
- Feature modules still do not depend on each other: the reader takes the notes panel from the app, which runs the notebook screens in a navigation graph of their own. The notebook and tutor are joined in the app.
- Panels are movable content, so what is in them survives a change between side by side and stacked.
- A rail from 600 dp; below it a bottom bar on the top-level screens. Only destinations that exist are listed (Home, Library, Notes, Tutor, Models); Testbook and Progress come with their parts.
- Words are dragged with "Hold to drag" on the selection bar, shown while notes are open; they arrive as an excerpt linked to the page. Text from other apps arrives as typed text. A tutor answer goes to the page as an AI block.
- On a folding screen the reader's divider starts at a vertical fold.
Limits: resizing was tried by changing the emulator's screen size, not with Android split-screen, a real rotation or a foldable. No screenshot tests (they need another library). "Add to page" was not tried with a model. The divider of the notebook layout ignores the fold.

## D-054 - Accessibility and display choices
Date: 2026-12-24 | Part: 4.9 | Status: accepted
- Settings (which replaces "Models" in the rail and leads on to it): theme, high contrast, wider spacing, less on screen, break suggestion. Kept in private preferences. All off by default and chosen by the student; nothing is inferred.
- Text size and "remove animations" come from the device.
- Keyboard: Ctrl+1 to 5 for the rail; Ctrl+Z and Ctrl+Y on a drawing; a focus ring on whatever the keyboard is on.
- A page of a file is a picture, so it carries its words for a screen reader, with an action for each mark on it.
- Automated checks are our own walk of the screens (names, 48 dp, headings) and a contrast test; the Android accessibility test framework is not added.
- Read aloud is an interface only; the engine is Stage 9. The dyslexia-friendly typeface is OpenDyslexic Regular and Bold (SIL OFL 1.1), approved by the owner and bundled unchanged; off by default. Pages of files are pictures and keep their own type.
Limits: see `docs/accessibility/CHECKLIST.md`.

## OPEN DECISIONS (to be resolved in the part shown)
- Runtime, models, embedding, vector index, PDF/OCR, handwriting, speech, symbolic engine, math renderer - Parts 0.5, 1.5-1.7 and the parts listed in AI_BUILD_PLAN.md section 5.2

## Master plan change proposals
Proposals to change the master plan (`AI_Local_Learning_Environment_Master_Plan.txt`, read-only) are listed here for the owner. Format: `MP-XXX | date | section | proposed change | reason | status`.

(none yet)

## D-055 - A full disk must not close or freeze the app
Date: 2026-12-24 | Part: 4.10 | Status: accepted
Found on the emulator with no free space: a notebook button that writes to the database closed the app, and once that was caught the screen stayed frozen, because the failure had cancelled the screen's own coroutine scope.
- `app/FullDisk.kt` survives an uncaught "database or disk is full" failure that comes from a coroutine or a background thread, and says the last change was not saved. Every other failure behaves as before. The release build keeps the coroutine marker's name (`proguard-rules.pro`).
- Page actions run in the view model, not the screen's scope. A failed journal replay or version copy no longer stops a page opening. The ink writer keeps going after a failed job and points at the file when a later write succeeds.
Not covered: screens other than the notebook page were not each tried with a full disk; a failed change elsewhere shows the message but that screen may need to be left and opened again.
Links: `app/FullDisk.kt`, `app/FullDiskTest.kt`, `feature/notebook`.

## D-056 - The evaluation gap is carried to the Stage 5 gate
Date: 2026-12-24 | Part: Stage 4 gate | Status: accepted (owner)
- seed-retrieval is below its stored baseline on the second PC (citation 26/27, unanswerable refused 19/20). The owner moved this check to the end of Stage 5, so Stage 4 passes with limits and Stage 5 starts.
- The Stage 5 gate does not pass until `python tools/eval_full.py` passes on the first PC, or the gap is explained and the owner accepts it. The baseline is not changed meanwhile.
- Risk taken: Stage 5 changes how the tutor answers, so a later drop may be harder to tell apart from this gap. The result files from this run are kept for comparison (`docs/eval-results/stage4-suite/`).

## D-057 - One dispatcher for every AI action
Date: 2026-12-24 | Part: 5.1 | Status: accepted
- `core/teaching/ActionDispatcher` takes an `ActionContext` (the request, the files in scope, memory lines) and returns a flow of events. Handlers are registered by action, so later stages add theirs without changing it. It replaces the reader's stand-in interface.
- Explain, Expand, Shorten and Ask use the grounded answerer. A typed "summarise this document" takes the broad path (D-035): up to 6 parts, 4 passages each, one request per part, every part cited. There is no second pass that merges the parts, to spare the small model.
- Test, Visualize, Practice question and Check my work are known actions with no handler yet and say so.
- The surrounding page text travels in the request but is not sent to the model; the search uses the selected words under their heading.
- Regenerating at another depth has its field (`ActionRequest.depth`); 5.3 gives it an effect. Memory lines stay empty until 5.9.
Limits: the Tutor tab still asks the answerer itself; only the reader goes through the dispatcher. Progress of a long summary is not shown, only the finished answer. The grounded check does not catch a sentence that reverses its source (ac-09).
Links: `core/teaching`, `app/di/TeachingModule.kt`, `tools/eval_tutor.py`, `datasets/seed-tutor`.

## D-058 - How to teach is decided by rules
Date: 2026-12-24 | Part: 5.2 | Status: accepted
- `TaskClassifier` and `PolicyEngine` are fixed rules; the same input gives the same `PolicyDecision` (plan 8.4). The model writes the words and decides nothing. The optional small-model assist (T5.2.1) is not built: a second request would about double the wait, and there is no measurement showing the rules need it.
- Order: an explicit request for the answer, then the mode, then the kind of task, then the level.
- Modes are data in `teaching-library/rules/modes-v1.json` (teachingStrategies 1.1.0). The default is Explain Clearly, which adds nothing to the request, so answers without a chosen mode are as before.
- The distress check (`core/safety`, safety rules 1.0.0) runs before the dispatcher's handlers and before the Tutor tab asks the model. A match shows the built-in message; the words are not logged, and in the Tutor tab not stored. The reader's chat keeps them on screen only. The rest of the safety behaviour is Part 5.7.
- The reason for a decision is kept with the answer on screen and shown by "Why this answer?". It is not written to the database.
Links: `core/teaching/PolicyEngine.kt`, `core/safety/DistressCheck.kt`.

## D-059 - What Explain is allowed to say, and which prompt it uses
Date: 2026-12-25 | Part: 5.3 | Status: accepted
- Explain keeps the source check: a sentence the passages do not support is removed. So analogies, outside examples and definitions from the model's own memory do not get through (T5.3.1 asks for them). A wrong explanation that looks right is the worse risk.
- Measured on 10 passages a level (EMULATOR-ONLY): `explain@1` answered 7 of 10 at the middle level and `grounded-answer@1` 9 of 10; for beginner 6 against 7 with shorter sentences (15 words against 20); advanced 10 against 8. So `grounded-answer@1` is used at the middle level and `explain@1` at the others. The samples are small; Part 5.10 should measure again.
- Depth wording is added only when the level is not the middle one. The level is the student's choice, else leans with their "simpler" and "deeper" requests. Age and identity play no part.
- The check-for-understanding is a fixed sentence under the answer, not written by the model, and no reply to it is graded yet.
- Response language is English only, the current language scope; quotes are the file's own words.
Links: `core/teaching/GroundedHandler.kt`, `LevelEstimator.kt`, `tools/score_tutor.py`.

## D-060 - A shortening that fails its check shows the original
Date: 2026-12-25 | Part: 5.4 | Status: accepted
- Expand and Shorten use only the selected words as their subject, up to 1200 characters. Shorten has its own prompt (`shorten@1`) and the selection is its only source; Expand may also use retrieved passages.
- A shortening is shown only if it is shorter, keeps every number, formula and condition word, keeps a "not", keeps at least half of the longer words, and does not reverse a sentence (`Fidelity.kt`).
- When it fails, the original text is shown with a note. The first fallback tried, keeping only sentences with numbers or conditions, was measured and dropped facts, so it was removed: with it 6 of 12 shown results kept every listed fact, with the original 9 of 12.
- The check is weak: it sees surface features, not meaning. The label says the text is AI-written and to compare it. Part 5.10 should set a target and measure against it; none was set in the plan.
Links: `core/teaching/Fidelity.kt`, `RewriteHandler.kt`, `datasets/seed-tutor`.

## D-061 - How the hint ladder keeps from giving the answer away
Date: 2026-12-25 | Part: 5.5 | Status: accepted
- The ladder applies to typed problems in Learn With Me, Practice and Exam Practice, or once the student asks for more help. Factual questions and the other modes are answered directly.
- Levels 1 and 2 use no model: a question about what is given, then a sentence of the file that holds no new result. Level 3 is the model's one question, if it passes. Levels 4 and 5 are cut from the model's solution before the line that reaches the answer. Anything that fails is replaced by a fixed hint.
- "Show the solution" or "just tell me" always goes to level 6, in every mode. Exam Practice gives two hints before that.
- A solution that only repeats the problem is refused; one with no value in it is labelled as the method only; any other is labelled as not checked by calculation. On Qwen3 0.6B one run gave "x = 4" where the answer is 5 and it passed the source check, so the label matters until Part 6 checks arithmetic.
- "Check what I typed" compares with that unchecked solution and says so; it does not say the student is wrong.
- Fading is only the offer of a similar problem (constants doubled).
Versions: dbSchema 16.0.0, systemPrompts 1.4.0 (explain@1, shorten@1, hint@1).
Links: `core/teaching/TutorHandler.kt`, `HintLadder.kt`, `LeakCheck.kt`, `core/database/Attempts.kt`.

## D-062 - A mistake is stated only when it can be checked
Date: 2026-12-25 | Part: 5.6 | Status: accepted
- What can be calculated (sums, products, a first-degree equation in x) is judged by calculation and is not sent to the model. A line that only partly reads, such as "x^2 = 9", is left alone.
- Otherwise the model replies to a schema. A mistake is shown only if its confidence is at least 0.75, the quoted words are in the student's statement and not in the file, and the evidence is in the file; it is labelled as judged by AI. Anything less becomes a question to the student.
- On Qwen3 0.6B this rarely states anything (1 of 9 wrong statements). That is preferred to telling a student that right work is wrong.
- The taxonomy is `ErrorType`; finer subject rules are Part 6. `MisconceptionRecorder` is where Part 5.9 keeps findings; it now only logs the kind, without any text.
Versions: systemPrompts 1.5.0.
Links: `core/teaching/WorkingCheck.kt`, `Diagnoser.kt`, `MisconceptionHandler.kt`.

## D-063 - Full evaluation after Parts 5.1 to 5.6
Date: 2026-12-25 | Part: 5.6 | Status: open, owed at the Stage 5 gate (D-056)
- seed-library and seed-grounded pass. seed-retrieval fails: abstention 0.90 (baseline 0.94), citation correctness and coverage 0.963 (1.0), unanswerable refused 18 of 20 (20 of 20).
- Against the Stage 4 run on this PC one item differs: rq-unanswerable-15, refused then, answered now from an unrelated mechanics passage ("...mitochondrion"). The typed-question prompt and passage assembly did not change, and the dropping of repeated sentences cannot turn a refusal into an answer, so this is most likely the model replying differently between runs. That is a reading of the code, not a measurement; a repeat run would show it.
- It also shows the word check is weak: two common words were enough to pass a wrong source. The baseline is not changed (D-045).

## D-064 - Follow-ups, safety and over-reliance
Date: 2026-12-25 | Part: 5.7 | Status: accepted
- The owner decided there is no human review or testing with people for now; the HG-EXPERT safety review is skipped, not passed.
- A follow-up is recognised by rules and resolved against the last 4 answers of the reader chat: the same question again at another depth, or the pointed-at step, formula or answer attached to the question. The transcript is not sent to the model. Older turns are not summarised in the reader; the Tutor tab keeps its rolling summary (Part 2.5).
- Safety: local rules first (`SafetyCheck`), one built-in reply per kind. The model is asked only about doubtful first-person wording and can only add the crisis message, so it cannot over-refuse a study question. It missed 2 of 6 such messages: the rules are a net with holes, not a guarantee.
- Over-reliance: an explicit request for the answer is always met. After 3 solutions taken without a try, one sentence suggests trying first. Every third problem solved asks for the key step. Nothing is counted across runs of the app; no streaks.
- Feedback on checked working quotes what the student wrote, says what is right or wrong and why, and asks the next step.
- PromptGuard also removes lines addressed to an "AI assistant/tutor/model:". A file that only holds another instruction can still be echoed; nothing acts on it.
Versions: safetyRules 1.1.0, systemPrompts 1.6.0 (safety@1).
Links: `core/safety`, `core/teaching/FollowUp.kt`, `SafetyClassifier.kt`, `Coaching.kt`, `datasets/safety/v2`, `docs/eval-results/stage5/safety.jsonl`.

## D-065 - The strategy library, its evidence and its releases
Date: 2026-12-25 | Part: 5.8 | Status: accepted
- The owner asked for the teaching to rest on published evidence and for no human review. What was read, what was only a search summary and what the app does about each finding is in `docs/teaching/research/evidence-2026-12.md`. No strategy is marked approved.
- `PolicyEngine` now picks its strategy by `rules/selection-v1.json`; the same requests get the same strategies as before.
- No extra wording was added to the model's prompt from the strategies: earlier runs showed added instructions lower how often it answers (D-059). Evidence changed the check-yourself sentence, the feedback (5.7) and the strategy texts.
- `attempt-before-instruction` is in the library but not selected automatically: its effect depends on a design the app does not run.
- `release.json` holds each strategy's version and checksum; `check_teaching.py` fails on an unreleased change.
- `strategy_outcome` keeps the strategy, what was seen (shown, asked simpler or deeper, solved, not yet), the document and the time. No words. These are observations, not proof of effect.
- Model fine-tuning (T5.8.6, optional) is left for later: it needs training data and hardware outside this run.
Versions: teachingStrategies 1.2.0, dbSchema 17.0.0.
Links: `teaching-library/`, `core/teaching/StrategyLibrary.kt`, `Outcomes.kt`, `core/database/Outcomes.kt`.

## D-066 - What is remembered, and what it changes
Date: 2026-12-25 | Part: 5.9 | Status: accepted
- Nothing the model says is written to memory as fact. Preferences and goals come from the student's own standing statements, matched by rules; mistakes only when calculation showed them. Model-diagnosed mistakes are not kept, which loses some real ones.
- A repeated statement confirms; a different value replaces the old one and keeps it as history, unless the old one is from a stronger source. Deleting removes the history too; removing a file removes its mistakes.
- Memory acts mostly through rules, not prompt text: a depth preference sets the level (which adds the wording to the request), "hints first" turns the default mode into Learn With Me for problems, a repeated mistake is a signal to the strategy rules. What was used is shown under "Why this answer?". What the student chooses on screen wins.
- A fact looked up uses nothing about the student.
- Session memory is what already exists: the last answers (5.7), the saved problem attempts (5.5) and the Tutor tab's rolling summary (2.5).
Versions: dbSchema 18.0.0.
Links: `core/memory/LearningMemory.kt`, `PreferenceExtractor.kt`, `core/database/Memories.kt`, `feature/settings/MemoryScreen.kt`.

## D-067 - The tutor baseline, and no tester trial for now
Date: 2026-12-25 | Part: 5.10 | Status: accepted
- The owner decided there is no testing with people for now. T5.10.4 (run the trial) is not done; its plan and success criteria are written beforehand in `docs/eval/TUTOR_TRIAL.md` and queued (Q-046). Nothing was fed back into the library from testers (T5.10.5).
- The figures of this run are the tutor's baseline. A baseline means "not to get worse", not "good enough": solving new problems (0 of 8) and spotting wrong statements (1 of 9) are poor with Qwen3 0.6B. Verified maths (Stage 6) and a larger model are the routes to better.
- The tutor suite is its own command and not part of `eval_full.py`, which compares retrieval datasets; run both on a model, prompt or rule change.
Links: `tools/eval_tutor_all.py`, `docs/eval-results/stage5/tutor-baseline.json`, `docs/eval/HOWTO.md`.

## D-068 - Stage 5 gate passed with limits
Date: 2026-12-25 | Part: Stage 5 gate | Status: accepted (owner agreed the rule beforehand)
The owner agreed before the run: pass with limits if no worse than 18 of 20 unanswerable questions refused and 26 of 27 citations correct; anything new or worse leaves the gate open; the baseline is not changed.

Checkpoint (EMULATOR-ONLY, aeroplane mode, Qwen3 0.6B, real database): `Stage5GateTest` answered about selected words, guided a problem in steps and checked it by calculation, answered directly, found a wrong sum and used a stored preference. Log: `docs/eval-results/stage5/gate/checkpoint.log`. Its search was a stand-in that returns one passage for every question, so it says nothing about retrieval.

Full evaluation: seed-library and seed-grounded pass. Seed-retrieval: citations 27/27 (was 26/27), unanswerable refused 19/20 (baseline 20/20). Two changes to answer checking got it there:
- a citation whose passage lacks some of the answer's key words gives way to a passage that has all of them;
- filler words ("this", "that", "with" and the like) no longer count as support. A sentence must pass both with and without them, so the check only got stricter.

What remains, and what this does not show:
- rq-unanswerable-12 ("balance a redox reaction in acidic solution") is answered from a passage on balanced equations. The files are on the subject but do not hold the method; a word check cannot tell. Claim-level verification is the route.
- Both changes were written after seeing the failing questions of these same sets, so the figures are optimistic for unseen questions.
- citation_coverage on seed-library is 0.56, as in its baseline.
- The tutor figures are the D-067 baseline: 0 of 8 new problems solved, 1 of 9 wrong statements pointed out.
- No pilot: the tester trial was not run and nothing was reviewed by a person (owner decision). Device checks stay queued (D-010).
- The fingerprint of the retrieval baseline stays out of date until a full run passes outright.

## D-069 - The maths engine as built
Date: 2026-12-25 | Part: 6.2 | Status: accepted
- Own code, no third-party maths library (D-009 stands): no licence to add, about 400 KB of debug classes before shrinking, nothing to load at startup.
- Polynomials and their fractions are exact; anything with a function, pi or e is compared at 48 points and says NUMERIC. A numeric "different" is certain; a numeric "same" is very likely, not proved. Where one side is defined and the other is not, the answer is UNKNOWN.
- Sandbox: no file or network access by construction; work is bounded by input length, nesting depth, number size, power and term limits rather than a timer.
- Not covered: inequalities, complex numbers, integration other than polynomials (areas are numeric), general non-linear equations.
- Measured on the emulator only; "all device tiers" waits for the device round (D-010).

## D-070 - How calculations are asked for
Date: 2026-12-25 | Part: 6.3 | Status: accepted
- Rules read the calculation from the student's own words first. The model is asked only when the rules cannot and the question has a number; its request is refused if it uses a number the question does not hold, or is not pure maths.
- A request made by the model is **not verified**: the sum is, the translation into the sum is not. It is shown as "I read this as ...".
- Change to T6.3.2: the result is not given back to the model for a second pass. The application writes it, so a small model cannot alter a computed number. One calculation per question.
- Untrusted text: neither the rules nor the model are ever given document text, so a document cannot start a calculation.
- Q4 (schema-valid 98%) is not separately measured; what was measured is end-to-end correctness on 35 cases.

## D-071 - How a student's working is judged
Date: 2026-12-25 | Part: 6.4 | Status: accepted
- Lines are judged against what the problem itself gives (its solutions, its value, its derivative), not against the line before, so any correct method passes. A wrong step is therefore one that stops being true, not one that is merely unusual.
- A line that keeps only some roots is allowed for the moment (cases are often written one by one) and is reported only if the root never comes back.
- The kind of slip is a guess from rules (sign, bracket, cancellation, one wrong number, else "does not follow"); the location is calculated.
- Unreadable or ambiguous lines (1/2x) are asked about, never marked wrong. Not handled: inequalities, two or more unknowns at once, word problems, trigonometric equations.

## D-072 - Units and quantities
Date: 2026-12-25 | Part: 6.5 | Status: accepted
- Own table of school units; compound units as written ("m/s^2", "J/(kg K)"). Degrees Celsius converts with its offset only on its own.
- A numeric answer within 0.5% counts as right, so g as 9.8 or 9.81 both pass.
- Constants were read from NIST (physics.nist.gov/cuu/Constants/Table/allascii.txt, 2022 CODATA) on 2026-12-25.
- Working with units is read only where operators have spaces around them ("5 m/s * 3 s"); other layouts are left unjudged, not marked wrong.

## D-073 - Showing and reading equations
Date: 2026-12-25 | Part: 6.6 | Status: accepted
- Displayed equations are drawn with KaTeX 0.19.1 (MIT) from the app's assets in a WebView that has the network and file access off. Emulator: 109 ms for the first, 5 ms median after. MathJax was not measured. Equations inside a sentence are written in symbols by the app, which also serves the clipboard, exports and screen readers.
- Formula reader: Pix2Text-MFR 1.5 (MIT, two ONNX files, 120 MB, optional). TeXlet (22 MB) and Texo report better or comparable scores but are AGPL-3.0, which the licence rules exclude. PP-FormulaNet-S (Apache-2.0) has no ONNX release.
- Only lines of a scanned page that look like maths are read a second time. Short scraps directly above or below are joined to them first. A reading under 0.9 mean token probability is dropped and the line reader's words stay; 0.9 was chosen on one drawn page, where the only bad output scored 0.80 and good ones 0.96 and up.
- Text in the file of a digital PDF is left as it is.

## D-074 - Calculation in the tutor
Date: 2026-12-25 | Part: 6.7 | Status: accepted
- "Checked by calculation" is put only on a result the engine computed from a request the rules read out of the student's words, or on the final answer of a solution that matches it. A request the model wrote is shown as "I put your question into maths as ...", not as checked.
- A written solution with a wrong line or another answer is asked for once more with the answer given; if it is still wrong it is not shown and the calculated answer stands alone. A solution whose answer cannot be confirmed but has no wrong line is shown with the calculated answer beside it.
- A calculation is answered even when the files do not cover it, which closes the case noted in D-035.
- Disagreements are logged as a count only, with nothing of the question.

## D-075 - Optional modules
Date: 2026-12-25 | Part: 6.8 | Status: accepted
- Only the chemistry module (T6.8.3) is built; it uses the engine's exact fractions to balance, and answers nothing when there is no single way to balance.
- Atomic weights: IUPAC CIAAW abridged standard atomic weights, read 2026-12-25; elements without one are not weighed.
- Programming and languages are documented as out of scope; physics diagram helpers wait for the diagram stage.

## D-076 - Subject-specific teaching and datasets
Date: 2026-12-25 | Part: 6.9 | Status: accepted
- Read on 2026-12-25 and written up in our own words: the WWC algebra practice guide summary (evidence rated minimal for solved problems and structure, moderate for alternative strategies), SERC's page on the Heller problem-solving steps (no evaluation data on the page), and RSC Education on difficulties with stoichiometry (small studies). The Johnstone triplet paper could not be fetched and nothing is based on it.
- Four draft strategies (maths x2, physics, chemistry), release 1.3.0; three explainer rules. The subject is read from the words of the problem by rules; a physics or chemistry problem starts with its own strategy and first hint.
- The subject sets were written before any run. The answer threshold in the test is 90%, under the 95% first intended, because the engine does not cancel a fraction (it changes where the expression is defined).
- Changed after the first run: fraction layout, answers stated in words, balancing solutions held to the last equation they write.

## D-077 - What the evaluation changed
Date: 2026-12-25 | Part: 6.10 | Status: accepted
- The model is no longer asked to turn a question into a sum in the app: on word problems its reading was wrong 7/12 (0.6B) and 5/11 (0.8B), while its own words were right 16/17. `Calculator` can still do it; `CalculationHandler` does not ask.
- A solution is no longer rejected for a rule shown for one part, a line naming the function or letters, or a rounded value.
- Qwen3 0.6B stays the default. Qwen3.5 0.8B (litert-community, Apache-2.0, `mixed48_h1024`, revision 425f6cc4, sha256 61c65dbc...) is four times faster on the emulator but answers from the files less often with the current prompts.

## D-078 - Stage 6 gate
Date: 2026-12-25 | Part: Stage 6 gate | Status: accepted (PASSED-WITH-LIMITS)
The owner agreed before the run: never show an unchecked answer as checked; pass with limits only with false "verified" at most 1% and wrong steps located at least 80% (target 85%); retrieval no worse than 19 of 20 unanswerable refused with all citations correct; anything worse leaves the gate open.
- Deliverables present: engine and tool interface, step checker, maths rendering, subject strategies and datasets, evaluation report.
- Checkpoint in airplane mode with the real model (`Stage6GateTest`): a calculation is labelled checked, a hint claims nothing, the full solution carries the calculated answer and no working that disagrees with it, the wrong third line is named, right working is accepted, a word problem is not shown as calculated. That run had no disagreement from the model to count; detection is shown on a written example there and on 26 wrong solutions in the report.
- False "verified": 0 on about a hundred cases, which cannot show a rate under 1%. Wrong steps located 18/19 (95%).
- Build, unit, lint and architecture checks and the database, equation, reader and app device tests pass; 5 permissions, no INTERNET.
- Full evaluation: seed-library and seed-grounded pass; seed-retrieval citations all correct, unanswerable refused 19/20 (baseline 20/20), the same question as at Stage 5. Not fixed: a rule made for that one question would be fitted to the test. Baseline unchanged, fingerprint out of date.
- Tutor suites: no figure worse than the Stage 5 baseline.
- Skipped by owner decision: subject-teacher review and human review of results. Not tablet-tested.

## D-079 - How tests and past papers are set up and stored
Date: 2026-12-25 | Part: 7.1 | Status: accepted (unattended; easy to change)
- A past paper and its mark scheme are ordinary imported files; which is which is chosen when the test is set up, not at import. No new document type, so no library change.
- No syllabus list exists in the app, so T7.1.4's mapping to syllabus items is not done.
- A saved test is not tied to its source files by a database key: the test and its marking stay when a file is removed (question sources keep a quote).
- The paper layout read (numbered questions, options in brackets, marks at the end of a line, a scheme with one value point per line) follows the general shape of published CBSE and AQA papers and mark schemes, looked up 2026-12-25 (cbseacademic.nic.in/web_material/SQP, filestore.aqa.org.uk). No real paper was copied; test papers are made up.

## D-080 - Answer keys, diagrams and numeric keys
Date: 2026-12-25 | Part: 7.2-7.4 | Status: accepted (unattended; easy to change)
- The key is saved in the same row as its question, not in a second table; what keeps it hidden is that screens are given `Question.asAsked()`, which has no key, until submission or a reveal. The database is private to the app either way.
- Figures are not read yet, so "label a diagram" questions ask for the parts in words.
- A model-written option or key that is only a number is thrown away: numeric keys come from the maths engine alone.

## D-081 - Questions built from the passage go before model-written ones
Date: 2026-12-25 | Part: 7.6 | Status: accepted (unattended; easy to change: `makersWith`)
- First run of `QuestionSuiteTest` with Qwen3 0.6B on the emulator, 20 passages (`docs/eval-results/stage7/questions.jsonl`): model-written questions passed the checks 12 times in 100 attempts (multiple choice 2/20, short 1/20, long 1/20, compare 3/20, scenario 5/20), 6 to 12 s each. Some that passed were still poor (a braking-car question that asks which speed is faster).
- So each kind tries the text-built form first and the model only where the passage gives nothing to build from.
- The same run showed text-built faults, fixed after it: true/false statements taken from "see the figure" lines, "stays changing", and unrounded option values. The fixed rules are checked on the same passages by `DatasetRulesTest`, so that check is not a blind one.

## D-082 - How answers are marked
Date: 2026-12-25 | Part: 7.8 | Status: accepted (unattended; easy to change)
- Picked options, numbers, units and formula working are marked by rule. A point in words is given when the answer says most of it the right way round; otherwise the local model is asked and must quote the answer.
- What only the model vouches for never earns full marks and is shown as "check this". Saying something the rubric lists as wrong also bars full marks.
- On the first run one wrong answer got full marks: it left out "resist". A rule for dropped reversing words (resist, oppose, prevent, avoid) was added after seeing that, so later figures on the same answers are not blind.

## D-083 - What the Testbook keeps and hands on
Date: 2026-12-25 | Part: 7.9 | Status: accepted (unattended; easy to change)
- The learning record of Stage 10 is not built yet. Marked answers give `ConceptMasteryEvidence`, worked out from the saved marking rather than stored twice. Sure wrong statements and slips are also remembered as mistakes, with whether help was used; marking the app was unsure of is used for neither.
- A copy of the Testbook is one JSON file at a place the student picks. Loading it adds tests that are missing and changes none that are there.
- Testbook is a fifth place in the rail and bar, so Ctrl+6 is now Settings.

## D-084 - Stage 7 gate
Date: 2026-12-25 | Part: Stage 7 gate | Status: accepted (PASSED-WITH-LIMITS)
The owner agreed before the run that without a human review the gate can at best pass with limits. Evidence: `docs/eval-results/stage7/gate/GATE.md` and `REPORT.md`.
- Limits: no person has reviewed any marking or question; marking target Q9 therefore not met; correct answers in the student's own words are often marked low and flagged; the 0.6B model writes few usable questions, so most are built from the passage text; no picture labelling; no syllabus mapping; not tablet-tested (Q-048).
- Models: 0.6B stays the default. 0.8B writes usable questions about three times as often and marks slightly worse; whether to use it for writing questions only is the owner's choice.
- The seed-retrieval miss is unchanged since Stage 5; the baseline is not moved.

## D-085 - Test questions are written by Qwen3.5 0.8B
Date: 2026-12-25 | Part: before 8.1 | Status: accepted (owner, in chat)
0.8B passed the question checks 35 times in 100 against 12 for 0.6B (`docs/eval-results/stage7/`). It is an optional second file; 0.6B stays the tutor and marks answers. The writer is loaded in place of the tutor while a test is made and the tutor is loaded again by its next request, so only one is in memory. A tutor question asked during that time is answered by 0.8B.

## D-086 - Stroke file version 2: a checksum, and nothing drawn is thrown away
Date: 2026-12-26 | Part: 8.1 | Status: accepted
- Version 2 ends with a CRC-32 of the file and holds, apart from the strokes on the sheet, every stroke since rubbed out, deleted or moved, each in its first form. Version 1 is still read and is rewritten as 2. An app from before this cannot read version 2.
- An undone line is not kept: undo takes back the drawing of it. The kept strokes cost space in proportion to what was taken off.
- No Jetpack Ink and no journal of single points: SPIKE-C (Q-004) is still undecided, and every finished stroke is already written whole and atomically. A kill test (`tools/ink_kill_test.py`) lost nothing in 10 rounds.
- On the emulator, 5,000 strokes of 40 points: written in 0.6 s, read in 1.9 s, drawn to a picture in 0.8 s. Ink latency and frame rate mean nothing there and are queued (Q-049).

## D-087 - Handwriting is read by PP-OCRv6 medium (words) and TexTeller 3 int8 (maths)
Date: 2026-12-26 | Part: 8.2 | Status: accepted (owner had allowed trying several readers)
Both read a picture drawn from the strokes, so no stroke-based recogniser is needed; none with a usable licence and trained English weights was found. Figures on real handwriting, on a PC (`docs/eval-results/stage8/readers-*.json`, `tools/hw_bench.py`):
- **Words**, share of characters wrong: PP-OCRv6 medium 12.8% (77 MB, 37 ms a line), PP-OCRv6 small 16.5%, PP-OCRv5 mobile (the scan reader) 18.3%, PP-OCRv5 server 24%, TrOCR small 27%, a PP-OCRv6 handwriting conversion of kraken's 29%, TrOCR base int8 65% (the int8 file seems broken; the 1.3 GB full one was not tried). All Apache-2.0 or MIT.
- **Maths**, formulas exactly right / symbols wrong: TexTeller 3 int8 52% / 33% (317 MB, 1 s), Pix2Text-MFR (the scan reader) 8% / 36%, PP-FormulaNet plus-S 3% / 71% (a third-party conversion). MixTex gave unusable output. TexTeller's full-size files (1.25 GB) read 30 tuning formulas a little better (23% of symbols wrong against 27%) and were too slow and large to carry on with.
- How thick the line is drawn matters much: the maths readers improved from about 60% to under 40% wrong symbols with a thin line on a tall picture.
- Symbols wrong stays high for TexTeller because its failures are runaway output; the app stops a reading that goes round in circles and marks it unsure.
- TrOCR fine-tuned on maths (AFL-3.0) was not tried: it has no ONNX files and is larger than TexTeller.
- Fallback: with no reader installed the strokes are kept and the student is told; typing stays possible everywhere.

## D-088 - Handwriting layout is found by rules on the strokes
Date: 2026-12-26 | Part: 8.4 | Status: accepted
Lines, side notes, drawings and reading order come from where the strokes are (`core/handwriting` `layout()`), not from a model: it is instant, needs no download, and says which parts it is unsure of so the student can be asked. On 40 made-up pages each of columns, paragraphs and side notes, built from real handwritten lines and not used while setting the rules, 659 of 660 parts were found and no page was wrong without saying so. These are tidy synthetic pages; real crowded pages will do worse and were not measured (`docs/eval-results/stage8/layout.json`).

## D-089 - Handwritten maths is confirmed before it is used
Date: 2026-12-26 | Part: 8.5 | Status: accepted (the plan asks for it, T8.5.2)
TexTeller 3 int8 reads the strokes to LaTeX. What it reads is shown as symbols for the student to put right or confirm; nothing checks or explains it before that. A reading that goes round in circles is stopped and marked unsure. For checking, LaTeX is turned into typed maths (`TypedMaths`); what has no typed form (integrals, subscripts, unknown commands) is not guessed at. In the app on the emulator the first 40 public formulas read 68% exactly, 14% of symbols wrong, 1.2 s each; the 200 on a PC gave 52% and 33%, so the first 40 are the easier ones and 52% is the figure to quote.

## D-090 - What can be chosen for reading
Date: 2026-12-26 | Part: 8.6 | Status: accepted
The whole drawing, a lasso selection (a word or a region), whole lines grown from it, or every drawing of the notebook. The panel says which before anything is read. "Add to Testbook answer" is a copy button: a running test and an open drawing are not on screen together, so text is pasted into the answer.

## D-091 - Strokes, readings and answers are three separate records
Date: 2026-12-26 | Part: 8.7 | Status: accepted
The stroke file is only read by everything after it. Readings and the app's answers are kept in a file of their own per drawing; reading again or correcting adds a version. Deleting a reading takes its answers and leaves the strokes; deleting the notebook takes all three. The sheet can show the strokes as first drawn, the read text is labelled as read, and answers are labelled as the app's and coloured apart.

## D-092 - Actions on handwriting run only when tapped
Date: 2026-12-26 | Part: 8.8 | Status: accepted
Explain, Summarize, Check and Practice appear only after the student confirms the reading, and go through the same dispatcher and safety check as typed requests. Explain answers from the student's files; Summarize answers from the writing itself; Practice varies an equation by rule and otherwise uses the Testbook's question writer. There is no background analysis and no setting to turn one on.

## D-093 - Checking handwritten solutions
Date: 2026-12-26 | Part: 8.9 | Status: accepted
A confirmed reading is put as typed steps and goes through the same check as typed working: by calculation where it can, against a solution from the files otherwise, saying which. The first wrong line is marked on the writing and a question asked, not the answer given. Lines with no typed form are listed as not checked. Nothing is added to progress or memory, which are kept per library file.

## D-094 - Strokes are not smoothed before maths is read
Date: 2026-12-26 | Part: 8.10 | Status: accepted
With every point jittering, the maths reader got 15% of formulas right; averaging close points brought that to about half. On slanted and sparse writing the same averaging lost some exact readings (60% to 53%, 68% to 62% on 60 formulas). Real pens do not jitter like the test, so the drawing is left as written. Revisit if tablet writing (Q-050) reads badly.

## D-095 - Stage 8 gate
Date: 2026-12-26 | Part: Stage 8 gate | Status: accepted (PASSED-WITH-LIMITS)
The owner agreed before the run that the gate may pass with limits if reading stays poor, keeping a step where the student confirms what was read. Evidence: `docs/eval-results/stage8/gate/GATE.md` and `REPORT.md`.
- Limits: not tried with a stylus, a tablet or anyone's real writing; wrong maths lines are flagged 23% of the time, so Q10 is only partly met; no tutor-model answers on handwriting were tried; no expert review of solution checking (HG-EXPERT).
- "Add to Testbook answer" is a copy button (D-090). Checks on handwriting are not counted in progress or memory (D-093).
- The seed-retrieval miss is unchanged since Stage 5; the baseline is not moved.

## D-096 - Links between ideas are read by rules
Date: 2026-12-26 | Part: 9.1 | Status: accepted (owner, in chat: small local models for now)
- Ideas and links come from the wording of sentences, each with that sentence as evidence. No model is asked to find links in 9.1, so nothing is inferred and no causal link lacks evidence.
- On `datasets/diagram/v1` (agent-labelled), documents not used for the rules: precision 22/37, recall 22/47 on the first run. After two fixes seen in that run's output (articles inside a term, "X is the A divided by B" read as a kind): 25/34 and 25/47, which is no longer a held-out figure.
- An idea's key is its lower-case singular name; this is the `Concept` id Stage 10 can use (T9.1.3).

## D-097 - Diagram format and checks
Date: 2026-12-26 | Part: 9.2 | Status: accepted
- Format 1, `docs/data/diagram.schema.json`, saved as JSON. A diagram with any problem is not drawn: missing or shared ids, dangling or self links, a kind or part of itself, a mind map that is not a tree, a claimed cause without causal wording, a link "from the file" without its sentence, more than 60 nodes or 80 characters in an app-written label.
- Every kind is built by rules. The model may only add links: one is kept when its sentence is in the passage and names both ends, is marked as the app's reading, and a cause without causal wording becomes "related". systemPrompts 1.9.0.
- The fallback when rules find no links is the mind map built from headings.

## D-098 - Where diagrams live
Date: 2026-12-26 | Part: 9.3 | Status: accepted
- Each diagram is a JSON file in the app's private storage, listed in a new Diagrams place. No database change, so it is easy to undo. "Put in a notebook" adds a picture block; the diagram stays editable only in Diagrams.
- Concept maps are laid out in layers, one group of linked ideas at a time (not force-directed): the same result every time and no lines behind unrelated boxes.
- Diagrams are not yet part of the app's data export or per-file deletion; a diagram of a removed file keeps its boxes and its quoted sentences. Listed in `docs/REVISIT.md`.

## D-099 - Showing what is not the file's own statement
Date: 2026-12-26 | Part: 9.5 | Status: accepted
- A link the app read for itself, or that only says two things go together, is drawn broken. A cause is a solid arrow only with a sentence that has causal wording; "associated with" becomes "related to".
- A comparison is a two-column table of the file's sentences about each thing. Its cells are whole sentences, not extracted attributes, so nothing is reworded.
- Simple charts from numbers in a file (part of T9.5.2) are not built; listed in `docs/REVISIT.md`.

## D-100 - Editing diagrams
Date: 2026-12-26 | Part: 9.6 | Status: accepted
- What a student writes is marked as theirs and drops the file's sentence; a change that makes no sense (a loop of "is part of", a thing linked to itself) is refused.
- Making a diagram again makes a new one, so an edited diagram is never overwritten and no merging is needed.
- Undo history lasts while the diagram is open; every change is saved at once.
- A box is asked about through the same dispatcher as marked words in the reader, with its links and source sentences as the surrounding text.

## D-101 - Speaking a question: Whisper base.en, microphone permission
Date: 2026-12-26 | Part: 9.7 | Status: accepted (owner approved comparing models and the permission for this stage)
- Four int8 ONNX models were compared on this computer with `tools/eval_speech.py` (`docs/eval-results/stage9/speech.json`), word error rate on read / accented / study sentences: Moonshine tiny 10.4 / 32.5 / 4.6 %, Moonshine base 8.3 / 27.3 / 4.3 %, Whisper tiny.en 11.8 / 32.8 / 6.9 %, Whisper base.en 10.2 / 22.6 / 6.2 %.
- Whisper base.en is used: clearly the best on accented speakers, who are the likely users, and it keeps the earlier choice of Whisper. Moonshine base is about twice as fast and a little better on clear reading; change to it if speed on real devices is too poor.
- It runs on ONNX Runtime, already in the app, not whisper.cpp. About 77 MB in two files the student imports; optional.
- The app now asks for `RECORD_AUDIO` (permissions 5 to 6), on the first tap of Speak. Audio is held in memory only, never written; the recording limit is 30 seconds; leaving the app stops it.
- What is heard goes into the question box to be checked; it is never sent by itself. Words the model was unsure of are named under the button.
- The model is closed after each use so that it never sits beside the tutor model (T9.7.4).

## D-102 - Spoken questions and orders
Date: 2026-12-26 | Part: 9.8 | Status: accepted
- A spoken question goes into the same box as a typed one, so context, memory and follow-ups work the same and voice and typing mix freely.
- A small fixed set of orders (`VoiceCommands`) acts only when the whole sentence is the phrase. Explain, summarise and test act on the selected words, or else the page in view.
- In the reader, a question saying "this" or "that paragraph" also carries the selected words. References to earlier answers use the follow-up handling of Part 5.7.

## D-103 - Reading aloud with the device's own voices
Date: 2026-12-26 | Part: 9.9 | Status: accepted
- Android `TextToSpeech`, using only English voices that report they need no network; no voice model is added to the app. Without such a voice the student is told how to add one.
- The words are given to the device's speech engine, a separate app whose behaviour this app does not control. A bundled voice (Piper or Kokoro with a permissive phonemiser) remains the alternative if that is not good enough.
- Before speaking, equations and symbols are put into words and citation marks removed (`SpeechText`). The word being said is marked. Speed and voice can be changed; speaking into the microphone, leaving the app or another app taking the audio stops or pauses it.

## D-104 - Stage 9 measurements
Date: 2026-12-26 | Part: 9.10 | Status: accepted
- The small model's extra links were poor (2 kept from 36 passages, neither matching the labels, about 3 minutes). The option stays, off by default and labelled; whether to remove it is revisited after Stage 11.
- No feature-matrix cell is promoted: nothing was measured on a tablet (`docs/eval-results/stage9/REPORT.md`).

## D-105 - Stage 9 gate passed with limits
Date: 2026-12-26 | Part: gate | Status: accepted
Passed on the emulator (`docs/eval-results/stage9/gate/GATE.md`). Carried forward: nothing measured on a tablet, no live speech, no human review (owner decision: no testing with people), diagram links incomplete, and the known seed-retrieval miss. Known misses are in `docs/REVISIT.md`.

## D-106 - Backup, restore and memory controls
Date: 2026-12-26 | Part: 10.1 | Status: accepted
- One backup file: app files (not models or exports), a `VACUUM INTO` copy of the database, three settings files, a checksummed list last. Optional passphrase: PBKDF2-SHA256 (600,000 rounds) and AES-256-GCM in pieces; no Keystore, as the file must open on another device.
- A restore is checked whole, then applied at the next start, before anything opens the database. It replaces; it does not merge.
- Moving devices is this file through the system file picker (USB, SD card or wherever the student chooses). No separate share button.
- The JSON copy of memory is export only. Language preference is left out: the app is English only.

## D-107 - Learning record (dbSchema 21.0.0)
Date: 2026-12-26 | Part: 10.2 | Status: accepted
- One migration adds all of Stage 10's tables (goals, concepts and their sources and links, evidence, revision).
- The record is gathered from what is already kept (reading place, chats, tutor problems, marked tests) by `Learning.refresh`, rather than written from each screen; rows are added once and what the student removes is flagged, not deleted, so it is not gathered again.
- A topic is an idea the file's own wording defines or links (the Stage 9 rules), not every word of a question.

## D-108 - Mastery rules
Date: 2026-12-26 | Part: 10.3 | Status: accepted
- Reading and asking stop at "studied". A full answer of the student's own, or two right picks, without help, is needed for "shown on your own"; two different kinds with one at application level or higher for "new setting". Self-marked cards never count as shown.
- A later wrong answer, or 30 days (60 for "new setting") without one, asks for revision.
- The numbers are choices, not measurements. On simulated answers they matter: changing the right-answer share or the gap moves about a quarter of borderline cases (`docs/eval-results/stage10/mastery-sensitivity.txt`). No educator has reviewed them (HG-EXPERT skipped: no testing with people).

## D-109 - Concept graph
Date: 2026-12-26 | Part: 10.5 | Status: accepted
- One concept per name as compared (case, articles and plurals aside); every file that uses it is kept as a source. Two different ideas with the same name would be merged.
- "Needs first" comes from the file's own "depends on" wording (marked so), or is guessed when a definition uses another defined topic (marked as a guess, confidence 0.5). No model is used. Loops are refused.
- A link the student removes is kept as removed so that it is not found again.

## D-110 - Revision scheduler and reminders
Date: 2026-12-26 | Part: 10.6 | Status: accepted
- Gaps: 1 day, 3 days, then 2.5 times the last; with difficulty 1.2 times; wrong starts again tomorrow; never over half the time left to an exam, nor over 180 days. Chosen, not fitted to any data.
- Cards: the file's defining sentence for a topic the student has worked on, and each mostly-wrong test answer with its key. The student can change, put off or dismiss any.
- Reminders are off until turned on, run once a day through WorkManager and name no topic. New permission POST_NOTIFICATIONS, added to the allow list in `tools/check_permissions.py`.

## D-111 - Adaptive practice
Date: 2026-12-26 | Part: 10.7 | Status: accepted
- "Practise what needs it" on the Testbook takes up to three recommended topics, resting ones practised in the last 12 hours, and writes a 5-question test from their files. About two questions in three come from passages naming those topics; levels follow how far the first topic has got.
- Checked on a 12-case set (`datasets/recommendation`) and simulated learners (`docs/eval-results/stage10/adaptive-selection.txt`). Simulated learners answer by the same assumptions the rules make; this shows the rules behave, not that students learn more.

## D-112 - Knowledge across files
Date: 2026-12-26 | Part: 10.8 | Status: accepted
- Each file's defining sentence is shown apart with its file and page. "These do not agree" uses the narrow check of Part 3.9 (same words, different number or a "not"), so that a warning is not wrong; other differences read "worded differently".
- The student's choice of file is used for the topic's card and for practice. It does not change how answers to questions are searched.
- On 12 gold pairs: no false warning, 2 of 6 disagreements shown only as "worded differently", 3 pairs not read as two definitions (`docs/eval-results/stage10/cross-document.txt`). Cross-document search with per-source citations is Stage 3 and 4's and was not changed.

## D-113 - Personalised teaching
Date: 2026-12-26 | Part: 10.9 | Status: accepted
- After remembered preferences, the learning record may set the depth (only if the student chose none) and mark a repeated mistake, only for topics named in the words in hand; fact look-ups are left alone. Each change is stated under "Why this answer?".
- It never changes the hint level or what may be revealed (tested over every task, mode and level). 12-case set in `datasets/personalization`, all met.
- Not measured: whether model answers are better or as correct with it. It adds only the depth wording Part 5 already uses. No session logs or testers (owner decision).
- The record is brought up to date after a test is marked and when the progress, revision or practice screens are used, not on every question.

## D-114 - Learning analytics
Date: 2026-12-26 | Part: 10.10 | Status: accepted
- Counts only, no percentages or scores. Right-without-help is compared between the older and newer half of the student's own answers, and only from three each. Every topic can show the rows it rests on (latest ten).
- Home shows suggested topics, goals and recent marks from what is kept. The record can be saved as JSON.
- T10.10.4 (do students understand it) skipped: no testing with people (owner decision). Not passed.

## D-115 - Stage 10 gate passed with limits
Date: 2026-12-26 | Part: gate | Status: accepted
- Evidence: `docs/eval-results/stage10/gate/GATE.md`. The checkpoint is shown part by part, not as one run over several sessions; that run belongs to the "student week" test of 11.1.
- Not done: any check by people (10.3, 10.6 review; 10.10 understanding), tablet checks.

## D-116 - Parts 11.1 to 11.6 are built against the emulator; the device round comes later
Date: 2026-12-26 | Part: 11.1-11.6 | Status: accepted (owner decision)
- The owner asked for the emulator now and will check on a real device afterwards, then have changes made.
- Parts 11.1 to 11.6 are recorded as device-pending. Nothing device-dependent is recorded as passed; thresholds are unchanged.
- Re-planning from device results (T11.1.7: SPIKE-A/B/C go or no-go, tier matrix, model defaults) waits for those results.

## D-117 - Module and package clean-up
Date: 2026-12-26 | Part: 11.1, 11.4 | Status: accepted
- Removed the empty `ai/llamacpp`, `ai/aicore` and `feature/onboarding` modules, and the reader's "Diagram" tab, which only said diagrams were not built.
- New `ui/common` module for screen pieces two features share (the maths view was copied in both). Features may depend on `core/*` and `ui/*`; `ui/*` only on `core/*`; arch tests hold this.
- The app package holds `arm64-v8a` and `x86_64` only: 32-bit devices were already refused by the tier rules.

## D-118 - "What works" is worked out from the files present, not from a tier table
Date: 2026-12-26 | Part: 11.2 | Status: accepted
- Feature F-004 asks for each feature shown as full, reduced or off with a reason. The tier matrix is all DRAFT and unmeasured, so the screen reports what the installed files allow and what the device can run, and says speed is unmeasured.
- Each model card shows its own licence. Before this, the MIT equation readers were shown, and accepted, under the Apache 2.0 text.

## D-119 - No inference or retrieval setting changed
Date: 2026-12-26 | Part: 11.3 | Status: accepted
- Emulator figures (`docs/eval-results/stage11/PERF.md`) gave no reason to change model, context, retrieval depth or caching, and tier choices need tablet figures.

## D-120 - A hot device: shorter long replies, background work waits, and the student is told
Date: 2026-12-26 | Part: 11.5 | Status: accepted, values DRAFT
- At thermal status severe or critical, unconstrained replies are cut to 256 tokens. Structured replies are not cut.
- One notice in the app frame says so on every screen.

## D-121 - A bare number is checked as the answer again
Date: 2026-12-26 | Part: 11.1 | Status: accepted
- The line-by-line step checker met "4" first and asked for an equation, so the calculation that judges a final answer never ran. The emulator round found it.
- When the checker cannot judge a single line that is just a number, calculation judges it; anything else still gets the checker's question.

## D-122 - Behaviour changes made while fixing the bug hunt
Date: 2026-12-28 | Part: 11.6 | Status: accepted by default, owner to review
- Marking: an answer is read as the number it arrives at, with its sign and unit. One root of a quadratic is "there is another", not wrong. Rounding is accepted to the places written. Writing the question out again does not finish it.
- Written answers: a different number, or a word of an opposite pair, is marked as not agreeing.
- "Test me" on selected words makes practice questions from them; "Visualize" draws a diagram of their page.
- A prepared restore is dropped when the backup screen is left without restarting.
- A file's chat is kept while the app runs, not on disk.
- What cannot be undone takes a second tap or a dialog.

## D-123 - Changes made in the second testing pass (2026-12-28)

- More first-person ways of saying someone is in danger or being hurt are met with the support message; a few everyday phrases ("cut myself shaving", "die my hair") are not.
- A past-paper question whose mark scheme has a single answer gives that answer all the question's marks, unless the question has parts.
- "ms^-1" and "ms^-2" are read as metres per second, not per millisecond.
- A number given in kelvin for an answer in degrees Celsius (or the other way) is accepted when it is the same temperature.
- A test with nothing that can be marked says so instead of "0 of 0".

## D-124 - The audience is 12 to 18 (owner, 2026-12-28)

- Replaces the age range of D-003. Nothing below 6th grade is served, and there is no age setting.
- Everything is held to what suits a 12-year-old: more kinds of question get a built-in reply, every model reply is checked before it is shown, and the Tutor tab prompt is version 2.
- Subject material and tutor strategies were written for 15-18 and have not been reviewed for 12-14.
- The redesign has one look; the younger-children look in the brief is dropped.

## D-125 - Gru has its own colours (owner, 2026-12-28)

- A fixed warm palette, light and dark, replaces Android's wallpaper-based colours, so the app looks the same on every device.
- Headings use the system serif; no font was added. High contrast, wider spacing and the dyslexia font work as before.

## D-126 - Study time is recorded by day (owner, 2026-12-28)

- Database schema 22 adds two tables, study time by day and the chosen daily goal. The owner approved the change. No file or topic names are kept in them.
- Only time on the reader, a notebook page or a test counts, not the app being open. The daily goal follows the student's usual time and can be changed; there are no streaks.

## D-127 - The remaining screens are redesigned as presentation only (owner, 2026-12-28)

- Tutor, Tests, Diagrams, Progress, Settings, AI models, memory and backup take the look of D-125. Nothing about the models, teaching, marking, downloads or stored data changes.
- The brief mentioned a Younger and Older theme; the one look of D-124 stays.
- Where the app holds no such information (last backup date, diagram categories, a test's subject) nothing is shown.

## D-128 - Optional cloud model with the user's own key (owner, 2026-12-28)

Context: the owner asked for an opt-in: a user who adds an API key uses that company's model, and the local model answers when there is no network. This changes D-018 (fully offline) and the "Local AI is the product" rule only for a user who switches it on.
Decision: local stays the default and the app works fully without a key. Claude and OpenAI keys are accepted. Google Gemini is left out: its API terms (read 2026-12-28) require users of the API to be 18 or older and bar apps likely to be used by under-18s, and Gru is for ages 12 to 18 (D-124). The key is added with a notice of what is sent and a confirmation of being 18 or older or a parent or guardian (a tick box; age is not verified). Every screen shows when the cloud is on, and saved chat answers record who wrote them. No network, a refused key or a limit falls back to the local model; a failure after text has appeared is shown as a failure. The distress second look stays on the device when a local model is loaded. Reading scans, handwriting, speech and search stay on the device.
Consequences: the app now asks for INTERNET; only `ai/cloud` uses the network (architecture test). Database version 23 (`conversation_message.source`). The key is encrypted with an Android keystore key and is in no backup. No new library. Not done: no request has been made with a real key; answer quality, safety and citation checks have not been evaluated against either company's models; the age and data terms of both companies need the owner's review before release.
Links: `ai/cloud/`, `core/modelmanager/`, D-018, D-124.

## D-129 - Blue study workspace, Inter and a dark sidebar (owner, 2026-12-28)

- The owner's visual design specification replaces the warm palette and serif headings of D-125. One look remains (D-124): the specification's younger theme was not built.
- Inter and JetBrains Mono (variable fonts, SIL OFL 1.1, from github.com/google/fonts) are packed in the app; the owner approved the download.
- Wide windows have a dark sidebar with three groups and a header with the path and a light and dark switch. Progress is a sidebar place, so Settings is now Ctrl+8.
- The label on the dark theme's blue is dark, not white, to be readable. Header search, notifications and a profile were left out: the app has nothing behind them.

## D-130 - Home redesigned; opened notebooks are remembered (owner, 2026-12-28)

- The owner approved a plan for Home: shortcut tiles, the last file with its first page, a goal ring, a smaller week chart, revision topics that open their passage, exams with days left, and notebooks.
- The ids of the last eight notebooks opened are kept in the app's private preferences, not in the database, and are not in a backup.
- Subjects, chapters and goal progress are not stored, so Home shows none.
