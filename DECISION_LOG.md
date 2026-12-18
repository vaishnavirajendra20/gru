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

## OPEN DECISIONS (to be resolved in the part shown)
- D-003 Launch segment (education level, region, curriculum, subjects, minors) - Part 1.1
- D-004 Language scope - Part 1.1
- D-005 Candidate features (master section 13A) in/out - Part 1.1
- Runtime, models, embedding, vector index, PDF/OCR, handwriting, speech, symbolic engine, math renderer - Parts 0.5, 1.5-1.7 and the parts listed in AI_BUILD_PLAN.md section 5.2

## Master plan change proposals
(none yet)
