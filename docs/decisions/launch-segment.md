# Launch segment decision (D-003)

Product specification: section 1A.1. Owner choice recorded 2026-12-22 (in chat). Revisit only through `DECISION_LOG.md`.

## Options offered

| | A. Senior secondary | B. Early undergraduate STEM | C. Lower secondary |
|---|---|---|---|
| Education level | Grades 11-12 / pre-university, ages about 15-18 | First-year university | Grades 8-10, ages about 13-15 |
| Primary subjects | Mathematics, physics, chemistry | Same three, deeper | Same three, simpler |
| Material | Textbooks with worked examples, exam-style questions | Long lecture-style texts, dense notation | Short chapters, simple notation |
| Notation load | Algebra, calculus basics, units, chemical equations | Multivariable calculus, linear algebra, heavy symbols | Arithmetic, basic algebra |
| Fit with verified reasoning (Stage 6) | Strong: step-checkable algebra, units and balanced equations | Weaker: needs a broader symbolic engine than the in-house one (D-009) | Weak need: little to verify |
| Model difficulty (small on-device model) | Moderate | Hard: long context, deep reasoning | Easier |
| Safety and tone | Teen-appropriate, exam pressure | Adult | Younger teen, stricter tone |
| Cost of datasets | Moderate | High | Low |

## Recommendation
Option A. It matches the three default subjects, makes the verified-maths engine useful, and stays within what a small on-device model can do.

## Decision
**Option A: senior secondary (grades 11-12 / pre-university, ages about 15-18).**

| Item | Value |
|---|---|
| Education level | Senior secondary / pre-university |
| Primary subjects | Mathematics, physics, chemistry (any other family needs a new decision) |
| Country or region | Not fixed. The first release is region-neutral. No specific exam board or syllabus is named, so the app never claims official curriculum alignment (master 1A.2). The optional syllabus import (Part 6.1 / 7.x) is the way a student maps their own syllabus. |
| Curriculum or exam boards | None named. Question styles use generic command words (state, explain, calculate, derive, compare). |
| Tone and safety | Teen-appropriate, encouraging, no streak pressure; static region-neutral crisis message (master 14A.2). |

## Consequences
- Notation: SI units, decimal point, standard algebra and calculus notation, chemical formulas and equations. Locale-specific conventions are out of scope for the first release.
- Verified reasoning (Stage 6) covers arithmetic, algebra, basic calculus, units and dimensions, and chemical equation balancing first.
- Evaluation datasets (Part 0.4 format) are written at senior-secondary level for these three subjects.
- No named exam board means the owner can add one later by recording a decision and supplying a reviewed syllabus mapping.
