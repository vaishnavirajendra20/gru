# Acceptance tests per stage (Part 1.10, T1.10.4 and T1.10.5)

Copied from the `Accept:` and stage-gate lines of `AI_BUILD_PLAN.md` (the plan stays authoritative). Device portions are deferred by D-010 and download wording is read as file import (D-018). Quality targets: `features/QUALITY_TARGETS.md`.

## Stage 0 - Project Setup, Evaluation Harness And Risk Spikes

- **0.1** environment status is documented; every missing prerequisite has an owner-facing instruction; gap list exists.
- **0.2** `tools/check.ps1` green on a clean checkout; app launches; module rules enforced; licence report generated.
- **0.3** schedule, risk-ordered critical path and human-gate calendar exist and reference part IDs of this plan.
- **0.4** running `tools/eval` on the seed set produces a stored result and compares with baseline; benchmark runner executes on a device/emulator (EMULATOR-ONLY label allowed here) and writes a result file.
- **0.5** four spike reports with real numbers (or clearly labelled blocked gates); summary written; any no-go has a fallback plan recorded in DECISION_LOG.md.
- **0.6** logs exist and are referenced from AGENTS.md; version registry is machine readable.

Gate - Deliverables: team/skills plan, working repo + CI, dependency map and schedule, evaluation + benchmark harness with seed datasets, four spike results, decision log.
Gate - Checkpoint (master): the team can run a benchmark and an evaluation dataset on a real device, and the riskiest assumptions have recorded go/no-go results.
Gate - Checklist: gate procedure of section 1.3 plus: `tools/check.ps1` green; harness regression detection proven; spike summary complete.

## Stage 1 - Product Foundation And Technical Validation

- **1.1** PRD and feature acceptance criteria exist; owner decisions D-002..D-005 are logged; targets ratified.
- **1.2** UX spec reflects findings; navigation validated; the tablet layouts for reader-plus-tutor are decided.
- **1.3** ADRs logged; skeleton builds with final SDK levels.
- **1.4** matrix lists real devices with measured values (or open gates); feature matrix draft exists.
- **1.5** at least one runtime demonstrates local inference on a target tablet with recorded numbers.
- **1.6** shortlist with measured evidence and licence verdicts; no model chosen on parameter count alone.
- **1.7** shortlist per component with data; each is replaceable behind its provider interface.
- **1.8** requirements table, safety spec, copyright policy and licence inventory exist.
- **1.9** draft teaching specification with traceable research notes; educator review requested or completed.
- **1.10** specification set complete; owner approves.

Gate - Deliverables: PRD, UX prototype, device matrix, runtime/model shortlist, data architecture, teaching strategy draft with research notes, risk register, staged acceptance criteria.
Gate - Checkpoint (master): the team can explain the product, demonstrate local inference on at least one target tablet, identify realistic hardware constraints and describe how teaching, memory and retrieval work.

## Stage 2 - Local Ai Engine, Model Management And Early Vertical Slice

- **2.1** no model-specific code in UI modules (architecture test); storage layout created on first run.
- **2.2** a real model answers a prompt on a target tablet through the interface only.
- **2.3** model loads only after validation; corrupt/partial files are rejected with a recoverable error.
- **2.4** responsive streaming and cancel on a real tablet.
- **2.5** long conversation stays within context; session survives app restart.
- **2.6** no crash on repeated load/unload and on background/foreground during generation (device run).
- **2.7** provider swap proven; reliability layer ready for use by later stages.
- **2.8** acceleration behaviour documented with real data; fallback path proven.
- **2.9** user can install, recommended-select, remove and roll back a model offline or online without crashes.
- **2.10** repeatable benchmark report; feature matrix cells for LLM size/context are measured, not draft.
- **2.11** a PDF imports offline and its page text is stored.
- **2.12** keyword search returns correct page for known queries (seed set).
- **2.13** comparison report stored; chosen minimal retrieval path logged.
- **2.14** harness run records groundedness, citation correctness and abstention numbers.
- **2.15** end-to-end flow works on a tablet with the internet disabled.
- **2.16** findings doc exists and drives concrete changes.

Gate - Deliverables: offline local inference, provider abstraction + reliability layer, lifecycle manager, model catalogue/manager, benchmark report, working vertical slice, slice findings.
Gate - Checkpoints (master): a supported tablet loads a local model, answers offline, streams, preserves a bounded session and recovers from model errors; a student can ask about an imported book offline and get a cited answer, and the team knows the main failure modes.

## Stage 3 - Document Intelligence And Local Knowledge Engine

- **3.1** robust import of PDFs and images with resumable state; originals untouched (hash verified).
- **3.2** parsing quality meets thresholds set in QUALITY_TARGETS; failures are explicit.
- **3.3** section tree usable for navigation and chunk parenting.
- **3.4** chunk quality measured by retrieval metrics; config versioned.
- **3.5** embeddings generated offline; re-embed on model change works.
- **3.6** indexes rebuildable from durable data; deletion leaves no orphans.
- **3.7** hybrid beats single-path baselines on the gold set (or logged why not).
- **3.8** compact, cited evidence package for any query within budget.
- **3.9** Q2/Q3 targets measured and met or logged.
- **3.10** baseline stored; any change to parser/chunker/embedder/retriever re-runs it automatically.

Gate - Deliverables: PDF (and image) ingestion pipeline, structure + chunk storage, FTS + vector search, hybrid retrieval, page-aware citations, retrieval evaluation dataset.
Gate - Checkpoint (master): a student imports a book, disconnects, asks questions and receives answers supported by the correct passages and pages (device airplane-mode run recorded).

## Stage 4 - Digital Learning Workspace

- **4.1** dashboard reflects real library and model status.
- **4.2** manage a library without data loss; scope picker feeds retrieval.
- **4.3** reading experience smooth on mid-tier tablet; selection yields exact SourceRef.
- **4.4** annotations persist and render correctly; original file hash unchanged.
- **4.5** each action produces a correctly shaped request.
- **4.6** no data loss in kill-testing; AI content separated from original notes.
- **4.7** natural writing feel on a real stylus tablet; strokes preserved exactly.
- **4.8** useful layouts on tablet sizes; no state loss on resize.
- **4.9** checklist passes; supports available in settings.
- **4.10** all workspace flows pass offline; issues triaged.

Gate - Deliverables: functional tablet workspace, reader and library, notebook + stylus, contextual toolbar, split-screen.
Gate - Checkpoint (master): a student can import a book, read, highlight, write notes and organize study material offline, with no AI required for basic workspace operations; usability test completed.

## Stage 5 - Contextual Ai Tutor And Built-In Teaching Engine

- **5.1** every toolbar action reaches a workflow with correct context.
- **5.2** policy decisions deterministic where specified, validated everywhere, traceable.
- **5.3** Explain meets groundedness and helpfulness criteria on the dataset.
- **5.4** fidelity check passes at target; failures fall back to a safer, more literal output.
- **5.5** ladder never leaks beyond level; student can always escalate.
- **5.6** diagnosis measured against human labels; uncertain cases ask, not assert.
- **5.7** safety behaviours pass dataset and expert review.
- **5.8** library versioned and traceable; selection accuracy measured.
- **5.9** relevant preferences and session state reach prompts; noisy memory is not created.
- **5.10** tutor suite baseline stored; tester trial completed (or gate logged) and written up.

Gate - Deliverables: contextual tutor, teaching policy, hint-first guided solving, Explain/Expand/Shorten, memory retrieval, evaluation suite, pilot results.
Gate - Checkpoint (master): the AI answers about selected material, guides through a problem, gives a direct explanation on request, identifies a misconception and uses relevant stored context offline.

## Stage 6 - Verified Reasoning And Subject-Specific Teaching

- **6.1** per-family specs reviewed by a subject teacher.
- **6.2** engine correct on the dataset within latency budget on the mid tablet.
- **6.3** tool loop reliable at the Q4 threshold.
- **6.4** localization accuracy >= target with human spot review.
- **6.5** unit errors detected and explained.
- **6.6** equations render offline and extracted formulas are mostly correct per measured rate.
- **6.7** no unverified numeric answer is presented as verified.
- **6.8** each built module passes its dataset; excluded modules are documented as out of scope.
- **6.9** datasets versioned and reviewed.
- **6.10** Q5 met or limitations explicitly accepted by the owner.

Gate - Deliverables: offline verification engine and tool interface, step checker, math rendering, subject strategies/datasets, verified-reasoning evaluation report.
Gate - Checkpoint (master): the tutor never presents an unverified numeric or symbolic answer as verified, detects model-tool disagreements, and localizes wrong steps at the set thresholds.

## Stage 7 - Test Generation, Answer Evaluation And Testbook

- **7.1** configuration produces a valid generation request.
- **7.2** ambiguity/invalid-key rate under threshold on human-reviewed sample.
- **7.3** questions tied to sources with rubrics.
- **7.4** rubrics validated by an educator on a sample.
- **7.5** transfer questions labelled and fair.
- **7.6** generated sets match requested difficulty profile.
- **7.7** answers stored with timing and help-used metadata.
- **7.8** agreement with humans at Q9 thresholds or limitations logged.
- **7.9** Testbook is persistent, inspectable, and feeds learning evidence.
- **7.10** Q9 met or limitations accepted by the owner; ambiguity is shown, not hidden.

Gate - Deliverables: test generator, multiple formats, structured evaluation, persistent Testbook, human-reviewed grading benchmark.
Gate - Checkpoint (master): students generate tests from their own material, answer, receive useful feedback, and revisit saved mistakes offline.

## Stage 8 - Handwriting Intelligence

- **8.1** no stroke loss in kill tests; round-trip fidelity exact.
- **8.2** recognition accuracy numbers on real student handwriting recorded.
- **8.3** transcription works offline with confidence shown.
- **8.4** layout metrics recorded; ambiguous layout asks the student.
- **8.5** measured expression-level accuracy; confirmation step implemented.
- **8.6** all selection scopes work with stylus and touch.
- **8.7** invariants proven by tests.
- **8.8** all actions work offline; none starts without user intent.
- **8.9** step-level checking works with confirmation of uncertain recognition.
- **8.10** Q10 measured; limitations documented per tier.

Gate - Deliverables: stable canvas, on-request recognition, separate original/recognized/interpreted artifacts, handwritten solution checking, recognition benchmark.
Gate - Checkpoint (master): the student can write naturally, select handwriting for analysis and keep the original writing unchanged even when recognition is imperfect.

## Stage 9 - Visual Learning And Voice Intelligence

- **9.1** extraction measured on a labelled sample (precision/recall of relations).
- **9.2** invalid diagrams never reach the renderer; fallback exists.
- **9.3** editable, source-linked maps render smoothly on mid-tier.
- **9.4** process diagrams validated and rendered.
- **9.5** no unsupported causal edges in evaluation set.
- **9.6** all interactions work with stylus and touch; edits persist.
- **9.7** voice question captured and editable offline.
- **9.8** spoken question about a selected paragraph returns a context-aware answer.
- **9.9** spoken answers with full controls offline.
- **9.10** stage checkpoint passes or limitations documented.

Gate - Deliverables: editable visual learning system, source-linked diagrams, local voice question workflow, spoken responses, offline multimodal evaluation.
Gate - Checkpoint (master): a student can ask a spoken question about a selected paragraph, get a context-aware spoken answer, and generate an editable source-linked diagram.

## Stage 10 - Adaptive Learning, Long-Term Memory And Revision

- **10.1** user can inspect, correct, export, delete and restore memory.
- **10.2** every profile claim traces to evidence records.
- **10.3** state transitions match the specification and are explainable.
- **10.4** history drives targeted tutoring without noise.
- **10.5** graph consistent, correctable and queryable.
- **10.6** recommendations are explainable and controllable.
- **10.7** recommendation quality dataset passes.
- **10.8** cross-document answers cite each source; conflicts shown.
- **10.9** personalization improves measured appropriateness and does not leak irrelevant memory.
- **10.10** analytics are understandable and evidence-based.

Gate - Deliverables: persistent learning profile, preference and teaching-outcome memory, concept graph, revision scheduler, adaptive practice, analytics, backup/restore.
Gate - Checkpoint (master): the app uses evidence from previous sessions to recommend useful revision and adjust teaching while explaining why.

## Stage 11 - Integration, Optimization, Security And Beta

- **11.1** scripted scenario passes end to end offline on the available device(s), and every queue entry has a recorded result (pass, fail with fix task, or `NOT-RUN` with the reason).
- **11.2** all model operations safe on all supported tiers.
- **11.3** Q6-Q8 targets measured and met or limitations logged.
- **11.4** stable memory/storage under stress scripts.
- **11.5** documented battery/thermal profiles per tier; no thermal shutdowns.
- **11.6** Q12 met on supported devices.
- **11.7** review report with all critical/high findings closed.
- **11.8** all scenarios recover gracefully; Q11 holds.
- **11.9** declared support is evidence-backed.
- **11.10** release candidate installs and runs offline; tester feedback triaged.

Gate - Deliverables: integrated application, optimized local AI experience, privacy/security review, device compatibility report, offline test report, beta build, known-limitations list.
Gate - Checkpoint (master): the app is stable on its declared supported devices, works offline for core learning workflows, preserves user data and meets the defined quality and performance criteria.
