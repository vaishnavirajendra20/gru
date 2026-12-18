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

## OPEN DECISIONS (to be resolved in the part shown)
- D-003 Launch segment (education level, region, curriculum, subjects, minors) - Part 1.1
- D-004 Language scope - Part 1.1
- D-005 Candidate features (master section 13A) in/out - Part 1.1
- Runtime, models, embedding, vector index, PDF/OCR, handwriting, speech, symbolic engine, math renderer - Parts 0.5, 1.5-1.7 and the parts listed in AI_BUILD_PLAN.md section 5.2

## Master plan change proposals
(none yet)
