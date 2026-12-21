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
Date: 2026-12-18 | Status: proposed (provisional) | Part: 0.2 / 1.1
Decision: placeholder application id `com.example.localtutor` until the owner chooses a final name (Part 1.1, task T1.1.4). Keep rename scripted.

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
- compileSdk 37.1, targetSdk 36, minSdk 24 (provisional; navigation-runtime 2.10.2 requires 24, so 23 does not build). Final values are decided in Part 1.3.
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

## OPEN DECISIONS (to be resolved in the part shown)
- D-003 Launch segment (education level, region, curriculum, subjects, minors) - Part 1.1
- D-004 Language scope - Part 1.1
- D-005 Candidate features (master section 13A) in/out - Part 1.1
- Runtime, models, embedding, vector index, PDF/OCR, handwriting, speech, symbolic engine, math renderer - Parts 0.5, 1.5-1.7 and the parts listed in AI_BUILD_PLAN.md section 5.2

## Master plan change proposals
Proposals to change the master plan (`AI_Local_Learning_Environment_Master_Plan.txt`, read-only) are listed here for the owner. Format: `MP-XXX | date | section | proposed change | reason | status`.

(none yet)
