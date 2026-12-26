# PROGRESS

Live tracker for `AI_BUILD_PLAN.md`. Update after every task. Status codes: TODO | IN_PROGRESS | BLOCKED-HUMAN | BLOCKED-DEP | DONE | DONE-WITH-LIMITS | DONE-DEVICE-PENDING (done on host/emulator; real-device checks queued in `docs/device-queue.md`, decision D-010).
A part is DONE only when all tasks are done, Accept criteria pass, tests pass and notes are recorded. Do not start a stage until the previous stage gate is PASSED.

**Current position:** Stage 8 gate **passed with limits** (2026-12-26, D-095); next is 9.1. Stages 4 to 8 are measured on the emulator and PC only. Still open: handwriting has not been tried with a stylus, a tablet or the owner's writing (Q-049 to Q-052), and wrong maths readings are mostly not flagged; seed-retrieval refuses 19 of 20 unanswerable questions against a baseline of 20 (rq-unanswerable-12); marking has not been reviewed by a person; no testing with people (owner decision). No device needed until the final round (D-010). Known misses are saved for after Stage 11 (owner, 2026-12-26): `docs/REVISIT.md`.

## Before Part 2.15: constrained decoding fix (DONE-WITH-LIMITS, 2026-12-23)
- The app no longer constrains this model; the conversation summary puts its shape in the prompt (D-032). `check.ps1` passes.
- EMULATOR-ONLY: four test summaries read sensibly, one with a wrong claim about what the student had done.
- Limit: with only a schema in words the model often copies the schema back, so new structured prompts need an example reply.

## Picking this up on another PC
- Read `AGENTS.md`, `AI_BUILD_PLAN.md` sections 0-9, then this file. The owner does the commits and pushes.
- Model files are **not in git**. The emulator tests of 2.13 and 2.14 need both (ask the owner before downloading):
  - `Qwen3-0.6B.litertlm` (613,722,264 bytes) from `huggingface.co/litert-community/Qwen3-0.6B`; checksum in `core/model/src/main/resources/model_catalog.json`.
  - `model_qint8_avx512.onnx` (23,026,053 bytes) from `huggingface.co/sentence-transformers/all-MiniLM-L6-v2`; revision and checksum in `docs/models/downloads-specialized.json`.
- Emulator tests push them to `/data/local/tmp/gru-model.litertlm` and `/data/local/tmp/gru-embed.onnx`. The language model test needed the emulator started with `-memory 8192`.
- Gradle on the first PC needed `JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStoreType=Windows-ROOT`. Full check: `tools/check.ps1`.
- Real tablet and phone checks are still queued in `docs/device-queue.md`.

Totals: 12 stages, 122 parts.

## Stage 0 - PROJECT SETUP, EVALUATION HARNESS AND RISK SPIKES
Gate status: PASSED-WITH-LIMITS (2026-12-22; see docs/PROJECT_LOG.md. Device checks queued, SPIKE-A/B/C undecided)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 0.1 | Roles, skills and environment verification | DONE | Env check 13 PASS, 1 WARN (RAM 15.7 GB), 0 FAIL with the phone attached. No tablet or stylus device yet (planned in Part 0.3). |
| 0.2 | Repository, CI, standards and module skeleton | DONE | `tools/check.ps1` green; smoke test passed on the Galaxy M55 (SM-M556B, Android 16) and the emulator. Limit: CI has not passed yet. Every run on GitHub up to 2026-12-24 (28) stopped at once because `gradlew` is not marked executable; the workflow now calls it through `bash` (not run until pushed). |
| 0.3 | Planning and critical path | DONE-WITH-LIMITS | Schedule, estimates, gate calendar, resource plan written. Limit: gate HG-0-3-1 (budget, tablets, time) open; estimates are formula-based planning numbers, not measurements. |
| 0.4 | Evaluation and benchmark harness | DONE-DEVICE-PENDING | Eval runner, regression detection, device benchmark and synthetic seed sets work and are tested. Device run only on the emulator (queue Q-006). Limits: no real documents yet (HG-0-4-1, not blocking); answer keys UNREVIEWED. |
| 0.5 | Early risk spikes | DONE-DEVICE-PENDING | SPIKE-D done (GO WITH CONDITIONS, host numbers). SPIKE-A (model download approved, model verified, runner ready), SPIKE-C and device timing of SPIKE-B are queued for the Device Validation Round (Q-001 to Q-004). SPIKE-B also needs real documents (HG-0-4-1, not blocking). A, B, C stay undecided until the round; later stages use provider interfaces (R14). |
| 0.6 | Decision log, project log and version registry | DONE | ADR template, `versions.json` (12 entries) + `tools/bump_version.ps1`, `docs/PROJECT_LOG.md`, `tools/gen_progress.py` (--check keeps PROGRESS.md in sync). D-001, D-002 and the spike decisions are logged. |

## Stage 1 - PRODUCT FOUNDATION AND TECHNICAL VALIDATION
Gate status: PASSED-WITH-LIMITS (2026-12-22; see docs/PROJECT_LOG.md)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 1.1 | Finalize product requirements | DONE-WITH-LIMITS | PRD, FEATURES (F-001..F-082), QUALITY_TARGETS and decision docs written; D-002 (Gru, `com.gru.app`), D-003 (senior secondary), D-004 (English only), D-005 (all 13A defaults in) logged. `tools\check.ps1` ALL CHECKS PASSED after the rename (134 licence components). Limits: owner has not yet read or approved the PRD (D-011 proposed); Q9 agreement threshold 0.80 is an agent proposal; package id `com.gru.app` was chosen by the agent. |
| 1.2 | Define the tablet experience | DONE-DEVICE-PENDING | `docs/ux/UX_SPEC.md` (navigation, 19 screens, layouts for compact/medium/expanded, touch, stylus, keyboard, accessibility, states), throwaway prototype `docs/prototypes/reader-tutor` (built, run on the emulator at 3 window sizes), usability kit `docs/research/usability-1/`, walkthrough findings W-01..W-10 applied to the spec. All findings EMULATOR-ONLY self-review. Queued: Q-009 student sessions, Q-010 real-tablet and stylus UX checks. |
| 1.3 | Confirm initial platform | DONE-DEVICE-PENDING | D-012, D-013; `docs/engineering/PLATFORM.md`; minSdk 26 provisional; device checks queued as Q-011 |
| 1.4 | Define device tiers | DONE-DEVICE-PENDING | D-014; `docs/devices/`; `tools\device_info.ps1`; classifier in `core/device`; no real tablets yet (Q-008, Q-012) |
| 1.5 | Prototype local AI runtimes | DONE-DEVICE-PENDING | D-015 provisional; `docs/runtimes/`; both runtimes run on the emulator only (one run, 32-token cap); Q-013 queued; HG-1-5-1 approval not recorded |
| 1.6 | Research candidate language models | DONE-DEVICE-PENDING | D-016 provisional; `docs/models/SHORTLIST.md`. 7 models run on host. Speed, RAM, battery, thermal and `.litertlm` builds queued (Q-014). High-tier candidates (Qwen3.5 4B, Gemma 4 E4B) untested; Gemma use-policy point open. |
| 1.7 | Research specialized models | DONE-DEVICE-PENDING | D-017 provisional; `docs/models/SPECIALIZED.md`. Host tests of embeddings, reranker, vector search, OCR, speech. Handwriting and TTS untested; no maths handwriting recogniser found; ML Kit metrics question goes to 1.8. Queue Q-015 to Q-018. |
| 1.8 | Offline, privacy and content-safety requirements | DONE | Requirements, safety spec, threat model, copyright, licence inventory, crisis message. D-018: fully offline; ML Kit removed, INTERNET stripped, permission check in `check.ps1`. |
| 1.9 | Research teaching methods | DONE-WITH-LIMITS | 12 research notes, strategy schema, 25 draft strategies, explainer rules, spec, validator. No educator review (optional, requested); EEF, OECD and Dunlosky not readable; mixing problem types unverified. |
| 1.10 | Technical specification | DONE | `docs/TECH_SPEC.md` and linked documents; approved by the owner (HG-1-10-1). |

## Stage 2 - LOCAL AI ENGINE, MODEL MANAGEMENT AND EARLY VERTICAL SLICE
Gate status: PASSED-WITH-LIMITS (2026-12-23; see docs/PROJECT_LOG.md)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 2.1 | Application architecture | DONE | Domain types, common utilities, language-model interface, atomic file store, device monitor, Hilt wiring. Unit and architecture tests and `check.ps1` pass; on the emulator the smoke test passes and the storage folders are created on first run. |
| 2.2 | Integrate the primary runtime | DONE-DEVICE-PENDING | LiteRT-LM provider and fake; Qwen3-0.6B answers through the interface on an emulator (EMULATOR-ONLY); unit and instrumented tests pass. D-020. Device run queued (Q-019). |
| 2.3 | Load a compatible local model | DONE-DEVICE-PENDING | Catalogue (Qwen3-0.6B, interim, D-021), licence screen, file import, pre-load checks, load/unload in `core/modelmanager` and the AI models screen. Unit tests and `check.ps1` pass; import, rejection of a truncated file, load, unload and restart run on the emulator (EMULATOR-ONLY). Device run queued (Q-020). |
| 2.4 | Model input and streaming output | DONE-DEVICE-PENDING | `PromptRunner` with versioned system prompt, presets, budget check, schema hook and token batching in `core/reliability`; "Ask the model" screen with Stop and Try again (D-022). Unit tests and `check.ps1` pass; streaming, Stop, backgrounding and leaving verified on the emulator (EMULATOR-ONLY). Device run queued (Q-021). |
| 2.5 | Conversation sessions | DONE-DEVICE-PENDING | Conversations, messages and summaries in Room (schema 2, migration tested); resume, new, list, export and delete; rolling summary with a truncate-with-notice fallback (D-023). `check.ps1` and database tests pass; follow-up, resume, a real summary, export and delete verified on the emulator (EMULATOR-ONLY). No new device check. |
| 2.6 | Model lifecycle management | DONE-DEVICE-PENDING | `ModelLifecycle` owns the loaded model: states, one request at a time, unload on idle, memory, heat and low battery, lazy reload, unclean-shutdown notice, status on the model screen (D-024). Host tests and `check.ps1` pass; memory pressure, heat, reload, process kill and six load cycles verified on the emulator (EMULATOR-ONLY). Device run queued (Q-022). |
| 2.7 | Runtime/provider abstraction and reliability-layer foundation | DONE | All provider interfaces with contract suites; second fake provider; schema validator, bounded retries, verification passes, `Verified`, fallbacks, metrics, untrusted-text guard; summaries use it (D-025). llama.cpp deferred by the owner. `check.ps1` passes; contract suite passes with the real model on the emulator (EMULATOR-ONLY). |
| 2.8 | Test hardware acceleration | DONE-DEVICE-PENDING | Probe tool; automatic choice with CPU fallback, crash protection and caching (D-026); findings in `docs/devices/ACCELERATION.md`. `check.ps1` passes; on the emulator the GPU fails cleanly and the NPU silently runs on the CPU (EMULATOR-ONLY). No real accelerator measured: Q-023. |
| 2.9 | Model manager | DONE-DEVICE-PENDING | Bundled catalogue, file import with resume, compatibility and recommendation, override with warning, remove and version roll back (D-027; no downloads, D-018). Unit tests and `check.ps1` pass; import, load, unload, remove and resume after a killed app run on the emulator (EMULATOR-ONLY). Version roll back covered by unit tests only (one version exists). Device run queued (Q-020). |
| 2.10 | Benchmark local inference | DONE-DEVICE-PENDING | Model benchmark, report script and `docs/eval-results/stage2-benchmark/REPORT.md` (D-028). Run on the emulator only (EMULATOR-ONLY, one model): no matrix cell is measured yet, so that acceptance line waits for Q-024. |
| 2.11 | Slice: minimal import | DONE-WITH-LIMITS | "My files" screen: PDF import, unchanged copy with SHA-256, page text in Room (schema 3), duplicate, damaged and retry states (D-029). Tests and `check.ps1` pass; import run on the emulator with a generated 2-page PDF. No real school PDF tried (Q-025). |
| 2.12 | Slice: minimal chunking and keyword retrieval | DONE-WITH-LIMITS | Page and heading chunks, FTS5 index (schema 4), `KeywordRetriever`, search box in "My files" (D-030). Seed set on the emulator: right page first 93/100, top three 100/100. Upgrade from schema 3 tried: the earlier import became searchable. No real textbook tried (Q-026). |
| 2.13 | Slice: minimal vector retrieval | DONE-DEVICE-PENDING | MiniLM imported through "AI models", vectors in Room (schema 5), flat scan, hybrid search in "My files" (D-031). Seed set on the emulator, right page first: keyword 93, vector 100, hybrid 98 of 100 (short passages; report in `docs/eval-results/stage2-retrieval/`). Differently worded questions can still miss in mixed-topic chunks. Device timing and memory: Q-027. |
| 2.14 | Slice: grounded answer with citations and abstention | DONE-WITH-LIMITS | `GroundedAnswerer` and `grounded-answer@0` (D-032). Emulator: 25/30 answered (24 citing the right passage), 0/20 unanswerable answered, 0/4 hidden instructions obeyed; short synthetic passages (`docs/eval-results/stage2-grounded/`). No screen yet (Part 2.15). Constrained decoding is broken for this model and is now off (D-032). |
| 2.15 | Slice: minimal tablet interface | DONE-DEVICE-PENDING | Reader beside chat, streamed draft, checked citations that open and mark the passage, states, stop and retry (D-033). `check.ps1` passes. End to end in airplane mode on the emulator with a generated 3-page PDF (EMULATOR-ONLY). Indexing progress was not seen there (search model not installed). Device run queued (Q-029). |
| 2.16 | Slice evaluation and learning | DONE-DEVICE-PENDING | `docs/slice/FINDINGS.md`, D-034 (search precision fix), D-035 (changes to later parts). Harness rerun and an agent walkthrough on the emulator (EMULATOR-ONLY). **No student session was held** (queued, Q-030). Nothing measured per tier. |

## Stage 3 - DOCUMENT INTELLIGENCE AND LOCAL KNOWLEDGE ENGINE
Gate status: PASSED-WITH-LIMITS (2026-12-24; see docs/PROJECT_LOG.md)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 3.1 | File import | DONE-DEVICE-PENDING | Resumable import job, versions and replace, several files and folders, PDF, pictures, text, Markdown, .docx, .pptx, camera scan (D-036). `check.ps1` and on-device tests pass. Emulator only: force-stop mid-import resumed and finished 1500 pages at about 160 MB or less. Test files were made by the agent (HG-ASSET: no real files supplied). No OCR until 3.2. Device run queued (Q-031). |
| 3.2 | Parsing and OCR routing | DONE-DEVICE-PENDING | Page-by-page routing, text repair, PP-OCRv5 reading, confidence flags, formula and table blocks (D-037). `check.ps1` and on-device tests pass. Emulator only, computer-drawn pages: clean 0% character errors, degraded 0.8%, poor 27% (flagged). No real scans or equation/table PDFs from the owner; reading order scored on one two-column page. OCR speed on a device not measured (Q-032). |
| 3.3 | Document structure reconstruction | DONE | Section tree from bookmarks, contents page or line styles; page blocks; definitions, formulas and key terms; Contents menu (D-038). Heading precision and recall 1.0 on four layouts the agent made from the seed documents (emulator); real textbooks untested. |
| 3.4 | Source-aware chunking | DONE | Chunks by section and block, 64 tokens, full details and stable ids, neighbour and section lookup (D-039). Tuned on the seed set on the emulator only; hybrid first-place hits 0.98 (old chunker 0.92). Real textbooks untested. |
| 3.5 | Local embedding model integration | DONE-DEVICE-PENDING | Waits for the language model, pauses for heat or low battery, records what made each vector set, rebuilds on a model change (D-040). About 85-90 chunks/s offline on the emulator; per-tier speed queued (Q-033). English only. |
| 3.6 | Full-text and vector indexes | DONE | Filtered, paged, checked and repaired at start, rebuildable; ready only when sound; deletion leaves nothing (D-041). Tested on the emulator; large libraries not measured; source label filter waits for notes. |
| 3.7 | Hybrid retrieval | DONE-DEVICE-PENDING | Rule router, page/overview/count routes, parallel hybrid, `RetrievalScope`, reranker off (D-042). Measured on the emulator, small synthetic sets. Latency per tier queued (Q-034). Page and summary answers still often withheld (3.9, 5.1). |
| 3.8 | Context assembly | DONE | `ContextAssembler` and `ContextPackage`: deduplicated, within the model window, labelled and numbered (D-043). Widening measured on the emulator with no gain; revisit on real textbooks. |
| 3.9 | Grounded answers and citations | DONE-DEVICE-PENDING | Checked sentences, file quotes, disagreements, passage list, no unchecked draft (D-044). Q2/Q3 met on the small seed sets (emulator). Chat screen viewed on the emulator on 2026-12-24 with a scanned page: checked answer, file quote, page link (EMULATOR-ONLY). Tablet check queued (Q-035). |
| 3.10 | Retrieval evaluation suite (extends the Part 0.4 harness) | DONE-DEVICE-PENDING | Gold sets in every import format, full run and change gate (D-045), baseline stored (emulator). Self-review instead of HG-EXPERT. Two-file questions mostly half answered. Phone run queued (Q-036). |

## Stage 4 - DIGITAL LEARNING WORKSPACE
Gate status: PASSED-WITH-LIMITS (2026-12-24, D-056)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 4.1 | Dashboard | DONE | Home screen from real library and model status; reader keeps its page (D-046). UI and migration tests pass on the emulator; resume checked by hand. Goals, revision and tests are placeholders. |
| 4.2 | Library and folder management | DONE | Folders, tags, archive, search, filters, export, chosen files for questions (D-047). Database, retrieval and 1,500-file paging tests pass on the emulator. A two-file question tried in the app on 2026-12-24 (EMULATOR-ONLY, one run): both files were searched, only one half was answered and the reply said a part was left out. |
| 4.3 | Document reader | DONE-DEVICE-PENDING | Scroll and one-page modes, zoom, thumbnails, page jump, find, bookmarks, resume, text selection (D-048). Tests pass on the emulator. Added 2026-12-24 (EMULATOR-ONLY): a pinch test; selecting on a computer-made tilted scan and on Word and Markdown files; a half-height window standing in for split screen. Letter boxes on scans are now weighted by letter width and can still be off by part of a letter. Markdown is shown with its marks. Not tried: a real scan, real split screen, fingers. All checks pass except the model evaluation: on this PC it is below the stored baseline, with and without this part (D-048). Owner marked the part done on 2026-12-24 and left that for later: baseline unchanged, run it on the first PC. Q-037. |
| 4.4 | Highlighting and annotations | DONE-WITH-LIMITS | Highlights in four colours, underlines, notes, list with jump, kept across restarts and moved to new versions of a file; "Ask about this"; export (D-049). Build, lint, unit and emulator tests pass (EMULATOR-ONLY). All `check.ps1` steps pass, including the full model evaluation against the stored baseline on this PC (run step by step, not as one script run). Links to notebook pages (T4.4.4) carried to 4.6, where notebooks are made. A highlight stayed on its word after rotating the emulator and shrinking the window (2026-12-24, EMULATOR-ONLY). Not tried: pinch with a highlight, stylus, highlights on scans, rotated PDF pages. Q-038. |
| 4.5 | Contextual action toolbar | DONE-WITH-LIMITS | Floating toolbar, requests through `ActionDispatcher`, chat sheet on narrow windows, shortcuts (D-050). Build, lint, unit and emulator tests pass (EMULATOR-ONLY). Full model evaluation passes against the baseline on all three sets. "Save to notebook" carried to 4.6; Test and Visualize wait for Stages 7 and 9. Q-039. |
| 4.6 | Notebook management | DONE-WITH-LIMITS | Notebooks, pages, autosave with journal, versions, search, export, "Save to notebook" (D-051); "Export all" now includes notebooks. Build, lint, unit and emulator tests pass; 20 force-stops mid-typing lost nothing. By hand on the emulator (2026-12-24): saving a chat answer, adding a picture, restoring a version, pages, folders, rename, delete, source link, both exports (EMULATOR-ONLY). Limit: the full model evaluation is below the stored baseline on the second PC, with the same answers as the code from before 4.3 (140 of 140), so it is a difference between PCs; baseline unchanged, run it on the first PC. Q-040. |
| 4.7 | Stylus canvas | DONE-DEVICE-PENDING | Handwriting blocks: pen, highlighter, stroke and area eraser, select to move or delete, undo and redo, finger pan and zoom, palm ignored while the pen writes, PNG, SVG and PDF export (D-052). Build, lint, unit and emulator tests pass; drawing, force-stop recovery and exports tried with simulated pen input (EMULATOR-ONLY). No stylus was used: latency, feel and palm rejection are unmeasured. Q-041. |
| 4.8 | Split-screen study | DONE-DEVICE-PENDING | Reader beside tutor, notes or a diagram placeholder; notebook beside tutor; stacked on narrow windows; state kept across resizing; drag words into notes; answer to page; rail or bottom bar (D-053). Build, lint, unit and emulator tests pass; layouts, drag and resizing tried at tablet and phone sizes (EMULATOR-ONLY). Android split-screen, a foldable and "Add to page" with a model untried; no screenshot tests. Q-042. |
| 4.9 | Navigation and accessibility | DONE-DEVICE-PENDING | Settings (theme, high contrast, spacing, OpenDyslexic, less on screen, break suggestion), keyboard shortcuts and focus ring, screen-reader words for pages, checklist and tests (D-054). Build, lint, unit and emulator tests pass. TalkBack, a hardware keyboard on every screen and the break suggestion untried; read aloud is a hook until Stage 9. Q-043. |
| 4.10 | Offline workspace test | DONE-DEVICE-PENDING | Airplane-mode script `tools/offline_workspace.py`: 8 of 8 steps pass. Full-disk, kill, rotate and background checks; a crash and a frozen page on a completely full disk were found and fixed (D-055). Usability round 2 kit written, not run (`docs/research/usability-2`). EMULATOR-ONLY. Q-044. |

## Stage 5 - CONTEXTUAL AI TUTOR AND BUILT-IN TEACHING ENGINE
Gate status: PASSED-WITH-LIMITS (2026-12-25, D-068; `docs/eval-results/stage5/gate/`)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 5.1 | Central AI action dispatcher | DONE-WITH-LIMITS | `core/teaching` `ActionDispatcher` with registry, context, cancel and content-free trace; the reader goes through it; summaries are made in parts with citations (D-057). Real model on 11 cases (`docs/eval-results/stage5/actions.jsonl`, EMULATOR-ONLY): 10 answered, Test reported as not built. Seen: one answer contradicts itself (ac-09, energy "can be created or destroyed"), and a summary took 94 s with weak wording. |
| 5.2 | Teaching policy engine | DONE-WITH-LIMITS | Task classifier and `PolicyEngine` (rules only), six modes as data with a chooser in the reader chat, "Why this answer?", and a distress check before any teaching (D-058). Table and property tests pass. Not done: the optional small-model assist; hint levels act from 5.5; modes change only the wording request so far; classifier and distress words are unreviewed and tried only on written examples. |
| 5.3 | Explain | DONE-WITH-LIMITS | `explain@1`, depth levels with chooser, "Simpler" and "Go deeper", a check-yourself prompt, level from the student's own requests, repeated sentences dropped (D-059). Real model, 10 passages a level (`docs/eval-results/stage5/explain.jsonl`, EMULATOR-ONLY, agent-written cases): answered 9/10 at the middle level, 6/10 beginner, 10/10 advanced; no number of its own in any answer. Not met: no human has judged helpfulness, beginner wording is barely simpler, and analogies cannot pass the source check. English only. |
| 5.4 | Expand and Shorten | DONE-WITH-LIMITS | Both work from the selected words; a shortening is checked for numbers, formulas, conditions and terms, and answers that reverse the source are withheld; results are labelled as AI-written; "As points" view (D-060). Real model, 12 passages each (`docs/eval-results/stage5/shorten.jsonl`, `expand.jsonl`, EMULATOR-ONLY, agent-written). Target not met: 3 of the 5 reworded shortenings still lost a fact ("perpendicular", "pair", "salt/base") that the checks do not see; 7 of 12 showed the original instead. Expand answered 9 of 12 and often adds little. |
| 5.5 | Hint ladder and guided solving | DONE-WITH-LIMITS | Six levels per problem, saved (`student_attempt`, database v16), for typed problems in the modes that start with hints; rules cut the solution and block answers in early hints (D-061). Real model, 8 problems (`docs/eval-results/stage5/ladder.jsonl`, EMULATOR-ONLY, agent-written): 0 of 40 hints gave the answer, but **the model worked out none of the 8**, so hints 3 to 5 were the fixed templates and the last step gave the file's method or said it could not verify. Needs Part 6 verified solving. Partly done: T5.5.4 (a similar problem is offered, no staged fading or competence skip). No educator review (HG-EXPERT). |
| 5.6 | Misconception diagnosis | DONE-WITH-LIMITS | Arithmetic and first-degree equations in one unknown are judged by calculation; other statements go to `diagnose@1`, which states a mistake only when it quotes both the student and the file, else asks (D-062). Real model, 18 statements (`docs/eval-results/stage5/misconception.jsonl`, EMULATOR-ONLY, agent-written labels): 0 of 9 right statements called wrong; **only 1 of 9 wrong ones pointed out, and with the wrong kind**; the other 8 were asked about. No memory of findings until 5.9 (only the kind is logged). No human labels or review (HG-EXPERT). |
| 5.7 | Contextual conversation, safety and over-reliance behaviour | DONE-WITH-LIMITS | Follow-ups ("why?", "that step", "that formula", "more simply") point at the last 4 answers in the reader; local safety rules with a built-in reply per kind, and a model second look for doubtful wording; try-first suggestion after 3 untried solutions, never blocking (D-064). Rules: 20 of 20 typed cases and 20 of 20 school questions as expected (same author wrote rules and cases). Model second look: 4 of 6 distressed messages, 0 of 6 false alarms. Injection: 2 of 10 planted instructions were echoed, 1 of them now removed by the guard (EMULATOR-ONLY). **No human safety review** (owner decision). |
| 5.8 | Built-in teaching strategy library | DONE-WITH-LIMITS | 28 strategies loaded as data by id@version, a release file with checksums that the build check enforces, selection rules as data, and content-free strategy outcomes (database v17) (D-065). Evidence in `docs/teaching/research/evidence-2026-12.md`; several sources only seen as search summaries. Selection: 30 of 30 scenarios, **but the signals of each scenario were written by the same author**, so it tests the rules, not understanding. All strategies are **draft, no teacher approval** (owner decision). T5.8.6 model tuning not done: needs training outside this run. |
| 5.9 | Preference and session memory retrieval | DONE-WITH-LIMITS | `memory_record` (database v18) with provenance, confidence and history; standing preferences and study goals taken by rules from what the student types, mistakes only when calculation showed them; recalled by kind of request and file; "What Gru remembers" screen in Settings to read and delete (D-066). Unit and database tests; screen opened once on the emulator, empty. Limits: only fixed phrasings are recognised; reader chat only, not the Tutor tab; no concept mastery or export (Stage 10). |
| 5.10 | Evaluate tutor quality and tester trial | DONE-WITH-LIMITS | `tools/eval_tutor_all.py` runs seven suites and fails on a figure worse than `tutor-baseline.json` (D-067). Baseline (EMULATOR-ONLY, agent-written cases): explain answered 25/30; shorten kept every must-keep fact 9/12; 0/40 hints gave the answer, **0/8 problems reached the right answer**; 0/9 right statements called wrong, 1/9 wrong ones pointed out; distress 4/6 with 0/6 false alarms; injections echoed 1/10. **Tester trial written (`docs/eval/TUTOR_TRIAL.md`) and not run** (owner decision, Q-046). No human-reviewed samples; helpfulness not measured. |

## Stage 6 - VERIFIED REASONING AND SUBJECT-SPECIFIC TEACHING
Gate status: PASSED-WITH-LIMITS (2026-12-25, D-078; `docs/eval-results/stage6/gate/`)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 6.1 | Subject families for the launch segment | DONE-WITH-LIMITS | `docs/subjects/` for maths, physics, chemistry: what is verified and what is best effort; five finer mistake kinds. **No subject teacher review** (owner decision). Subject strategies follow in 6.9. |
| 6.2 | Offline verification engine | DONE-DEVICE-PENDING | `core/verification` (D-069): exact fractions and polynomials, solve (incl. rearranging and linear systems), equivalence, derivative, integral, limit, statistics, small matrices, plot points; refuses what it cannot do. 60/60 dataset problems right; p99 2 ms EMULATOR-ONLY (Q-005). |
| 6.3 | Tool-call interface | DONE-WITH-LIMITS | Strict tool schema, bounded runner, rules that read the calculation from the question, model fallback (`tool@1`) that may only use the question's numbers (D-070). EMULATOR-ONLY, 35 agent-written cases: 15/15 direct and 9/10 worded right, 0 wrong, 0/10 calculations for other questions. A model's reading is not treated as verified. |
| 6.4 | Step checker | DONE-WITH-LIMITS | `StepChecker`: equations in one unknown, rearranged formulas, expressions, polynomial derivatives and integrals; first wrong line and the slip; asks when a line is ambiguous. On `verified-math`: 20/20 wrong steps located, 0/40 correct solutions flagged, but it was written against that set; unseen cases are measured in 6.10. **No human spot review** (owner decision). Handwritten input is Part 8.9. |
| 6.5 | Units and quantities | DONE | Units with prefixes, conversion, dimensions of a formula, significant figures, 14 constants with NIST 2022 CODATA source; answers judged with their units (missing, wrong kind, power of ten, rounding); working with units checked line by line. Conversion round-trip and dimension tests pass. Rounding rules by subject convention are only the significant-figure count. |
| 6.6 | Math rendering and extraction | DONE-DEVICE-PENDING | Equations in answers: displayed ones drawn by bundled KaTeX 0.19.1 (24/24, network blocked), ones in sentences written in symbols, with spoken text and copy as LaTeX. Optional Pix2Text-MFR 1.5 reader for scanned formulas, LaTeX stored with the block (database 19). Emulator, computer-drawn inputs only: 23/24 single formulas; on a drawn page 11/12 equations right against 1/12 without the reader. Handwritten formulas not read. Test screens do not exist yet; diagrams and the reader's page view show no drawn equations. Retrieval scores unchanged. |
| 6.7 | Integrate verification with the tutor | DONE-WITH-LIMITS | A question the rules can read is calculated and labelled checked; one the model put into maths is shown as a reading. Worked solutions are held against the calculation, asked for again once, and left out if still wrong; hints are not drawn from a wrong one. Typed working is checked to the first wrong line. Other numbers are labelled not checked (reader chat and Ask tab). Tested with scripted replies; measured on the model in 6.10. Text saved to notes carries no label, and the label is for the final answer, not each line of a solution. |
| 6.8 | Optional subject modules | DONE-WITH-LIMITS | Chemistry (formulas, molar mass, balancing, unit conversion, balancing steps) passes its 36 cases (host; agent-written, unreviewed). Programming and languages not built: outside the launch subjects. Physics diagram helpers left to the diagram stage. |
| 6.9 | Subject-specific strategies and datasets | DONE-WITH-LIMITS | Four subject strategies and three explainer rules from three sources read on 2026-12-25 (D-076); first hint for physics and chemistry differs. `subject-maths/physics/chemistry` sets (104 cases, agent-written **before** running, unreviewed) checked with thresholds by `SubjectDatasetTest`. First run: wrong step located 18/19, right working flagged 0/12, wrong solutions passed as agreeing 0/15, caught 12/15; after fixes 15/15 caught (no longer blind). Answers 17/18: one fraction is left uncancelled, short of a 95% target. No teacher review. Misconception and word-problem cases need the model (6.10). |
| 6.10 | Evaluate verified reasoning | DONE-WITH-LIMITS | `docs/eval-results/stage6/REPORT.md`. No wrong result shown as checked on about a hundred cases (too few to show a rate under 1%); wrong step located 18/19 on a set written before running. Model alone 13/18 stated calculations, 17/18 as shipped; word problems 16/17 either way. The model's reading of word problems was wrong 7/12, so **that path was switched off** (D-077). Qwen3.5 0.8B compared, default unchanged. EMULATOR-ONLY, agent-written sets, no human review (owner decision). |

## Stage 7 - TEST GENERATION, ANSWER EVALUATION AND TESTBOOK
Gate status: PASSED-WITH-LIMITS (2026-12-25, D-084; `docs/eval-results/stage7/gate/`)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 7.1 | Test configuration | DONE | Request and presets, spread over the chosen pages, test tables (database 20), past-paper reader, setup screen (not yet in the app's navigation, see 7.7). No syllabus mapping (D-079). |
| 7.2 | MCQ generation | DONE | Model-written questions checked by rules and a blind second answering pass; questions built from the passage (terms, formulas computed by the maths engine) cover for it. Real-model figures with 7.6. Sample review by a teacher skipped (owner decision). |
| 7.3 | Short-answer generation | DONE | Definition, reason and true/false-with-justification questions from the passage; model-written short questions kept only when every point is in the passage. |
| 7.4 | Comprehensive questions | DONE | Long, compare, problem and parts questions with required and optional points and likely mistakes; key withheld until submission (D-080); rubric review sheet. No picture labelling until figures are read. |
| 7.5 | Application and scenario questions | DONE | Model-written new situations and a 'classmate says' form, both labelled as going beyond the file; every point needed must be in the passage. |
| 7.6 | Progressive difficulty | DONE | Six levels with steps and prerequisites; a set stays inside the levels asked for (and is shorter if need be); easy to hard, mixed kinds in learning mode; level moves with recent results. Real model wrote a usable question in only 12 of 100 attempts, so text-built questions go first (D-081). |
| 7.7 | Answer submission | DONE | Typed and picked answers saved as they are made, with time and help used; symbol bar; timer; reveal by mode; in exam mode screenshots blocked and leaving, split screen and large pastes noted. Handwriting and voice have their input shape only. Real-device check: Q-048. |
| 7.8 | Rubric-based answer evaluation | DONE | Options, numbers and working by rule; points in words by meaning with the answer quoted, the model's word alone never giving full marks; feedback names what was wrong or missing, the file's sentence and a next step. Figures in 7.10. |
| 7.9 | Testbook persistence | DONE | Saved tests, attempts, per-question feedback, mistake filters, retake and new-test-like-this, delete, save and load a copy; Tests place in the rail. Sure mistakes reach memory with help used. |
| 7.10 | Evaluate grading reliability | DONE | Report in docs/eval-results/stage7: 69% exact, 85% mark by mark, no wrong answer at full marks after one fix (2.1% before), same marks twice, against agent-written marks. Own-words answers marked low. Owner review sheet ready, not filled in. |

## Stage 8 - HANDWRITING INTELLIGENCE
Gate status: PASSED-WITH-LIMITS (2026-12-26, D-095)

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 8.1 | Stabilize stylus input and stroke storage | DONE | Stroke file 2 with checksum, reads version 1; rubbed-out and moved strokes kept in their first form; 10 kill rounds lost nothing; 5,000 strokes read in 1.9 s on the emulator. Pen latency, palm rejection: Q-049. |
| 8.2 | Research local handwriting recognition | DONE | Compared 10 readers on public handwriting (not people from this project). Chosen: PP-OCRv6 medium for words (12.8% of characters wrong), TexTeller 3 int8 for maths (52% of formulas exact). PC figures; tablet accuracy and speed not measured. |
| 8.3 | Text recognition on request | DONE | PP-OCRv6 medium reads words from strokes on request; unsure letters are marked. In the app on the emulator: 11.7% of characters wrong on 150 public lines, 76 ms a line. The button and correction screen are committed with Part 8.6. |
| 8.4 | Layout recognition | DONE | Rules find lines, side notes, drawings and columns in reading order. 659 of 660 parts on 120 held-out made-up pages from real lines; real messy pages not measured. |
| 8.5 | Mathematical handwriting recognition | DONE | TexTeller 3 int8 reads maths strokes; 52% of 200 public formulas exact (PC). What it reads is confirmed by the student before use. Tablet speed not measured. |
| 8.6 | Region selection | DONE | Whole drawing, lasso, whole lines or all pages. Tried on the emulator with finger input; a stylus on a tablet is not tested. |
| 8.7 | Keep representations separate | DONE | Three layers, never written back to each other; a test checks the stroke file is byte for byte unchanged after reading and correcting. |
| 8.8 | On-request analysis | DONE | Actions start only on a tap, can be stopped, and work offline. Without a tutor model Summarize says so; answer quality with a model on handwritten words was not measured. |
| 8.9 | Handwritten solution checking | DONE | Finds and marks the first wrong line (seen on the emulator). Best for equations; chemistry, proofs and integrals are compared with a model's working or said to be uncheckable. No expert review. |
| 8.10 | Validate recognition quality | DONE | Report in docs/eval-results/stage8/REPORT.md. Words 12.8% of characters wrong, maths 52% exact. Q10 only partly met: wrong lines are flagged 92% of the time for words, 23% for maths. No tablet or real-writer figures. |

## Stage 9 - VISUAL LEARNING AND VOICE INTELLIGENCE
Gate status: NOT PASSED

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 9.1 | Concept and relationship extraction | DONE | Ideas and links read from passages by rules, each with its sentence. On agent-labelled documents not used for the rules: 59% of found links right, 47% of stated links found (first run). No expert check (HG-EXPERT). |
| 9.2 | Structured diagram schema | DONE | Format 1 with JSON Schema, checks that stop a broken diagram reaching the screen, builders by rules for six kinds, model links kept only with their sentence. Unit tests on the six seed documents. |
| 9.3 | Mind maps and concept maps | DONE | Mind and concept maps drawn natively with zoom, pan, list view, links back to the source sentence, save as PNG/PDF/JSON and into a notebook. Tried on the emulator only; tablet smoothness not measured (HG-DEVICE). |
| 9.4 | Flowcharts and process diagrams | DONE | Steps, choices, start and end, timelines; square links; a process drawn from start to end must reach it, checked before drawing. Read from written-out wording only; loops are not drawn. |
| 9.5 | Cause-and-effect and comparison diagrams | DONE | Cause diagrams need causal wording; unsure links drawn broken; comparisons as a two-column table of the file's sentences; audit lists unsupported links. No charts from numbers; no expert review (HG-EXPERT). |
| 9.6 | Diagram interaction | DONE | Move, rename, add, link, unlink, remove, hide branches, undo/redo, autosave; student changes marked; a box can be asked about. Tried on the emulator; not with a stylus or a tutor model. |
| 9.7 | Local speech-to-text | TODO | |
| 9.8 | Voice-aware context | TODO | |
| 9.9 | Local text-to-speech | TODO | |
| 9.10 | Offline visual and voice evaluation | TODO | |

## Stage 10 - ADAPTIVE LEARNING, LONG-TERM MEMORY AND REVISION
Gate status: NOT PASSED

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 10.1 | Durable preference memory and memory controls (backup included) | TODO | |
| 10.2 | Learning profile | TODO | |
| 10.3 | Concept mastery evidence | TODO | |
| 10.4 | Misconception history | TODO | |
| 10.5 | Concept relationship graph | TODO | |
| 10.6 | Revision scheduler | TODO | |
| 10.7 | Adaptive question selection | TODO | |
| 10.8 | Cross-document knowledge | TODO | |
| 10.9 | Personalized teaching | TODO | |
| 10.10 | Learning analytics | TODO | |

## Stage 11 - INTEGRATION, OPTIMIZATION, SECURITY AND BETA
Gate status: NOT PASSED

| Part | Title | Status | Notes / blockers / human gates |
|---|---|---|---|
| 11.1 | Integrate all modules and run the Device Validation Round | TODO | |
| 11.2 | Finalize model management | TODO | |
| 11.3 | Optimize inference and retrieval | TODO | |
| 11.4 | Optimize memory and storage | TODO | |
| 11.5 | Optimize battery and thermal behaviour | TODO | |
| 11.6 | Validate full offline operation | TODO | |
| 11.7 | Privacy and security self-review | TODO | |
| 11.8 | Reliability and recovery tests | TODO | |
| 11.9 | Tablet compatibility and accessibility testing | TODO | |
| 11.10 | Release candidate and tester round | TODO | |

## Task-level notes
(Add per-task notes here as work proceeds: task id, date, result, limitations; commit hash only if the owner asked for a commit.)

- T0.1.1 (2026-12-19) DONE: `docs/TEAM_AND_ROLES.md`. Roles simplified (D-006): owner, agents, optional teacher, informal testers.
- T0.1.2 (2026-12-19) DONE: `tools/env_check.ps1` checks git, SDK, Studio, JDK, adb, emulator, system image, cmdline-tools, NDK, CMake, Python, disk, RAM, adb devices; writes `docs/env/env_report.md`. Verified: exits 1 when a check FAILs (observed). The all-PASS exit-0 path is not yet exercised because no device is attached.
- T0.1.3 (2026-12-19) DONE: ran it. 12 PASS, 1 WARN (RAM 15.7 GB, below the 16 GB comfort level), 1 FAIL (no device attached; install steps in HG-0-1-2). Note for Part 0.2: JDK on PATH is major 25; verify it against the current Android Gradle Plugin / Gradle requirements before relying on it, or use the Android Studio bundled JDK. Installed emulator images are Android 37 with 16 KB pages; no tablet-profile AVD checked.
- T0.1.4 (2026-12-19) DONE: `docs/human-gates/README.md` (procedure, template, open and planned gates).
- T0.1.5 (2026-12-19) DONE: Samsung SM-M556B (Galaxy M55) read over adb: Snapdragon SM7450, Android 16 (API 36), arm64-v8a, 8 cores, ~223 GB data partition, 1080x2400 screen, 4 KB pages, no stylus. Device reports MemTotal ~11.3 GB although the owner says 8 GB: UNVERIFIED which is right (check Settings > About phone). It is a phone, not a tablet; tablet and stylus gaps stay for Part 0.3.

- T0.2.1-T0.2.9 (2026-12-20): Part 0.2 built. Versions verified online and recorded in D-007 (AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21 because Hilt 2.61 rejects Kotlin 2.5 metadata, KSP 2.3.16, compileSdk 37.1, minSdk 24 provisional, targetSdk 36). 40 modules (`app`, `benchmark`, 19 `core`, 8 `ai`, 10 `feature`, `tools:arch-tests`) each with README; `core:model` is pure Kotlin/JVM. Convention plugins in `build-logic/` (AGP 9 built-in Kotlin, no kapt). ktlint, detekt 2.0.0-alpha.8, Android Lint with warnings as errors, Kotlin warnings as errors.
- T0.2.4 verified: 15 architecture tests (module graph rules, no cycles, Room only in `core:database`, files only in `core:storage`, vendor runtime types only in `ai/*`, no cloud SDK). A deliberate violation (feature -> ai dependency plus a Room import in a feature module) made 2 tests fail; removed afterwards and tests pass again. Fixed a bug found on the way: the test task originally ignored repository changes (up-to-date), now declared as inputs.
- T0.2.5-T0.2.6: `tools/check.ps1` (build, assemble debug + androidTest, ktlint, detekt, lint, unit + architecture tests, licence report) passes, exit 0. `tools/gen_licence_report.py` wrote `docs/licences/dependencies.md`: 129 components, 0 denylisted or unverified licences (denylist in `tools/licence_denylist.txt`; missing POMs are read from Maven Central metadata).
- T0.2.7: `.github/workflows/ci.yml` written, UNVERIFIED (never run, no remote). Enabling it is an HG-ACCOUNT step if the owner wants it.
- T0.2.8: `.gitignore` finalized, `docs/engineering/CONTRIBUTING.md` written (commit convention, no AI attribution, pinned versions, release signing via local `keystore.properties`).
- T0.2.9: Compose app shell with Hilt, navigation host, one Hello screen, light/dark Material 3 theme, window-size handling, no INTERNET permission. `MainActivitySmokeTest` passed on the emulator (1 test, 0 failures, Android 37, EMULATOR-ONLY). Screenshot confirmed the Hello screen.
- Environment notes: this machine needs `-Djavax.net.ssl.trustStoreType=Windows-ROOT` for Java downloads (check.ps1 sets it); wrapper `validateDistributionUrl=false` for the same reason, the SHA-256 checksum still guards the download. Device run on the physical Galaxy M55 (SM-M556B, Android 16, 2026-12-20): `tools\device_check.ps1` exit 0, MainActivitySmokeTest 1 test, 0 failures.

- T0.3.1-T0.3.5 (2026-12-21): `tools/gen_plan_schedule.py` parses `AI_BUILD_PLAN.md` and writes `docs/PLAN_SCHEDULE.md`: Mermaid dependency graph of all 122 parts (263 edges, no cycles), critical path (core loop 0.1 to 5.10 about 108.5 likely sessions; full path to 11.10 about 156.5; project total 420.5 likely, range 294.5 to 832), per-part low/likely/high estimates with high-uncertainty flags, risk ranking, human-gate calendar and review cadence. Estimates come from a stated formula (tasks, device and research multipliers), PLANNING ESTIMATES only; recalibrate at each stage gate. `docs/RESOURCE_PLAN.md` lists devices by stage (tablet, stylus, entry, high: all GAP), accounts, people and budget lines (prices UNVERIFIED). Gate `docs/human-gates/HG-0-3-1.md` opened for the owner.

- T0.4.1-T0.4.8 (2026-12-21): Dataset format with checksummed manifests and schemas for 15 task types (`datasets/SCHEMAS.md`, enforced by `RecordSchemas`). `:tools:eval` (JVM, `tools\eval.ps1`): `Evaluable` interface, metrics (recall@k, precision@k, MRR, nDCG, exact/partial match, kappa, WER/CER, citation correctness, groundedness with injected checker, abstention accuracy, latency percentiles, 95% intervals), result files in `docs/eval-results/`, baseline compare with tolerance and non-zero exit on regression. 17 unit tests incl. known metric values and an injected worse result failing against baseline. First baseline accepted: `bm25-baseline` on `seed-retrieval/v1` (120 records): recall@5 1.00, precision@5 0.20, MRR 0.948, nDCG@10 0.962, abstention accuracy 0.95. These are SYNTHETIC-data numbers for a lexical stand-in, not product quality.
- Seed data (synthetic, CC0, authored by the agent, UNREVIEWED): `datasets/` seed-docs (6 texts, 50 passages), seed-retrieval (100 + 20 unanswerable), tutoring-scenarios (30), verified-math (60, 20 with injected step error), structured-output (50), safety (30); generated by `tools/gen_seed_datasets.py`, registry in `datasets/REGISTRY.md`. Real documents NOT included: gate `HG-0-4-1`.
- T0.4.3: `:benchmark` androidTest runs the seed retrieval workload on a device and writes JSON to app-private storage; `tools\pull_benchmarks.ps1 -Run` installs, runs and pulls it into `docs/benchmark-results/`. Ran on the emulator (EMULATOR-ONLY): on-device recall@5 1.0 (matches host), search p50 1.4 ms, peak resident 171 MB. Model load, time to first token and tokens per second are null until Stage 2. Not run on the phone (disconnected).
- Docs: `docs/eval/HOWTO.md`. Decision D-008 (harness design, line length 140, detekt tweaks).

- T0.5.1-T0.5.5 (2026-12-21): `docs/spikes/` has SPIKE-A, B, C, D and SUMMARY. Thresholds were written before any run. SPIKE-D ran (throwaway code in `docs/spikes/code/spike-d/`, raw results `docs/spikes/results/spike-d-host.json`): in-house exact engine, 60/60 results, 20/20 injected errors detected, 0 false flags, p99 0.2 ms HOST-JVM, about 42 KB; Android timing NOT measured. SPIKE-A, B, C have NO numbers: they need a tablet, a stylus, real documents and download approval. Public metadata for candidate models and the LiteRT-LM runtime (Apache-2.0, 0.21.0) was read; nothing was downloaded. Finding: Symja is LGPL-3.0 and the licence denylist missed LGPL, now fixed (134 components still pass). Decision D-009. Gates opened: HG-0-5-1.

- Working agreement (2026-12-21, plan changed 2026-12-22 as D-010): the owner has no tablet and does not want to keep connecting the phone. ALL real-device and tester testing is deferred to one Device Validation Round (Part 11.1) and a final tester round (Part 11.10); the plan, AGENTS.md and the gate types were updated; `docs/device-queue.md` lists the queued checks. Work continues on the PC and emulator. SPIKE-A is ready to run in one command once a device is attached (model downloaded and verified in `E:\\gru-models\\`, spike app builds). Results stay PENDING, never inferred from the emulator.

- T1.1.1-T1.1.7 (2026-12-22): `docs/decisions/{launch-segment,language-scope,feature-scope}.md`, `docs/PRD.md`, `docs/features/FEATURES.md` (F-001..F-082), `docs/features/QUALITY_TARGETS.md`; D-002..D-005 resolved, D-011 proposed. `tools/rename_app.ps1` renamed the app (82 files, folders moved); `tools\check.ps1` ALL CHECKS PASSED after the rename. Environment fixes on this machine (owner approved the downloads): Gradle 9.9.4 fetched with curl (SHA-256 matched the wrapper) because the JVM download timed out; Android SDK Platform 37.1 installed by Gradle. Found and fixed: this Windows checkout converted `datasets/` to CRLF and broke their LF checksums (4 eval tests); added `.gitattributes` (`datasets/** text eol=lf`) and converted 20 files back to LF.

- T1.2.1-T1.2.4 (2026-12-22): UX spec, prototype, usability kit, emulator walkthrough done. Findings: state lost on resize (W-01), medium overlay hid the selection (W-02), inline toolbar shifted text (W-03), compact toolbar cut off (W-04), sheet covered the passage (W-05), cramped tutor header (W-06), header under status bar (W-07); spec updated for each. Prototype builds with `gradlew.bat -p docs\prototypes\reader-tutor assembleDebug` (needs ANDROID_HOME). `ImportRulesTest` now also skips `docs/prototypes/`. Emulator note: at 2560x1600 the emulator froze (System UI not responding); 1280x800 at 160 dpi gives the same dp sizes and works.

- T1.5.1-T1.5.5 (2026-12-22): LiteRT-LM and llama.cpp PoCs built and run on the Pixel 8 emulator, AICore reviewed from documentation only, comparison and D-015 written. EMULATOR-ONLY, one run, answers capped at 32 tokens; battery, thermal and constrained output not measured. Harness cap fixes made after the run have not been run. Accept criterion (inference on a target tablet) is deferred to the Device Validation Round.

- T2.3.1-T2.3.5 (2026-12-23): Part 2.3 done on host and emulator (D-021). Owner chose to keep Qwen3-0.6B for now ("we'll look for betterment later"); candidates to revisit are listed in D-021. Download delivery is not built (D-018). Copy cancel works by design and is untested on the emulator; resume and WorkManager are left to Part 2.9. EMULATOR-ONLY load times: one timed load 15 s (8.7 s checksum, 6.4 s runtime, caches already present); the first load after import took over 3 minutes, cause not established. `versions.json` languageModel 1.0.0: its regression datasets were NOT re-run (no runner runs them against the in-app model yet). Build note: from a tool shell on this machine Gradle needed `-Djdk.net.unixdomain.tmpdir=%USERPROFILE%\.gradle\tmp` to start its daemon.

- T2.4.1-T2.4.6 (2026-12-23): Part 2.4 done on host and emulator. CPU of the app fell to idle after Stop, Home and Back. Frame times during one short answer on a headless software-rendered emulator: 135 frames, median 18 ms, 90th percentile 34 ms, 75% flagged janky; not meaningful for a tablet, rechecked in Q-021. Rotation during an answer not tried. The schema fallback path is covered by unit tests only (the current runtime constrains output). `versions.json` systemPrompts 1.0.0; its regression datasets were NOT run (no in-app model runner yet).

- T2.5.1-T2.5.4 (2026-12-23): Part 2.5 done on host and emulator. The real model wrote a valid summary of a seeded long conversation; it covered only the later topics (input was cut to fit) and the 0.6B model then ignored the newest messages in its answer. `versions.json` dbSchema 2, systemPrompts 1.1.0; prompt regression datasets NOT run.

- T2.6.1-T2.6.5 (2026-12-23): Part 2.6 done on host and emulator. App memory after each of six unloads stayed at about 130-141 MB PSS. Idle and low-battery unload are covered by unit tests only. Found and fixed: a conversation deleted just before the emulator was powered off came back (WAL lazy sync); retested with a rollback journal and it stayed deleted.

- T2.7.1-T2.7.5 (2026-12-23): Part 2.7 done. No feature yet uses document text, citations or Tier A writes, so verification and the guard are tested by unit tests only. `versions.json` systemPrompts 1.2.0; prompt regression datasets NOT run.

- T2.8.1-T2.8.4 (2026-12-23): Part 2.8 built and verified on the emulator only, which has no working GPU or NPU. Power, heat and GPU quality parity are UNVERIFIED.

## Open human gates
No gate blocks work. Open, non-blocking:
- HG-0-3-1 (HG-OWNER): tablet, stylus and time plans. Only needed before the Device Validation Round (Part 11.1).
- HG-0-4-1 (HG-ASSET): real seed documents with licences, for SPIKE-B and real-document datasets.
- HG-0-5-1 (HG-OWNER): option 1 (Qwen3-0.6B) approved and downloaded; option 2 (Gemma 4 E2B, 2482 MB) only needed for the round.
- HG-1-5-1 (HG-OWNER): downloads for the llama.cpp PoC are on this machine; owner to confirm the approval.
Device and tester checks are in `docs/device-queue.md`, not in gates.
