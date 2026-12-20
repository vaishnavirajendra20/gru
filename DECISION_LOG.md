# DECISION LOG

Every technical or product decision goes here (master plan Rule 30). Never edit the master plan; propose changes in the last section.

Entry template:
```
## D-XXX - Title
Date: YYYY-MM-DD | Status: proposed | accepted | superseded by D-YYY | Part: s.p
Context:
Options considered (with evidence/links to results):
Decision:
Consequences / follow-ups:
```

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

## OPEN DECISIONS (to be resolved in the part shown)
- D-003 Launch segment (education level, region, curriculum, subjects, minors) - Part 1.1
- D-004 Language scope - Part 1.1
- D-005 Candidate features (master section 13A) in/out - Part 1.1
- Runtime, models, embedding, vector index, PDF/OCR, handwriting, speech, symbolic engine, math renderer - Parts 0.5, 1.5-1.7 and the parts listed in AI_BUILD_PLAN.md section 5.2

## Master plan change proposals
(none yet)
