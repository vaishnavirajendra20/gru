# Stage 7 evaluation: questions and marking

2026-12-25. Emulator only (x86, 8 GB), not a tablet. No person has reviewed any of it.

**How to read these figures.** The test sets were written by the agent that built the code, and the expected marks are the agent's, not a teacher's or the owner's. They show whether the app behaves as intended on those cases. They do not show how well it marks real students.

## Marking (`datasets/grading/v1`, 68 answers to 10 questions)

| Marking | Exact total mark | Given too much | Given too little | Wrong answers given full marks |
|---|---|---|---|---|
| Rules only, first run | 43 (63%) | 4 | 21 | 1 of 48 |
| App with 0.6B, first run | 47 (69%) | 5 | 16 | 1 of 48 (2.1%) |
| App with 0.6B, after the fix (D-082) | 47 (69%) | 5 | 16 | 0 of 48 |
| 0.6B judging on its own | 48 (71%) | 14 | 6 | 9 of 48 (19%) |
| App with 0.8B, first run | 45 (66%) | 4 | 19 | 1 of 48 |

- Only the first-run rows are blind. The fix was made after seeing which answer got through.
- 0 of 48 does not show a rate under the 2% target: one wrong case in 48 is already 2.1%.
- Mark by mark, the final app agreed with the expected marks on 85% of marks. The target (Q9, at least 0.80 on answers reviewed by the owner or a teacher) **is not met**, because nobody has reviewed them.
- The same answer got the same mark both times on 68 of 68.
- "Check this" was shown on 26 answers; 14 of those had the wrong mark. Of the 42 marked without it, 7 were wrong (17%). The warning is informative, but its absence is not a guarantee.
- **Weakest: correct answers in the student's own words**, exact on 5 of 16. They are mostly marked too low and flagged. Contradictions and misconceptions were exact on 7 of 14; 5 answers got part of the marks they should not have.
- Partial answers 5 of 6, calculations (value, method, slip, answer only) 10 of 10.
- A model call took about 4.6 s per answer (0.6B) on the emulator.

## Writing questions (`datasets/question-generation/v1`, 20 passages)

Model-written questions that passed the checks, out of 20 attempts each:

| Kind | 0.6B | 0.8B |
|---|---|---|
| Multiple choice | 2 | 6 |
| Short | 1 | 13 |
| Long | 1 | 6 |
| Compare | 3 | 8 |
| Scenario | 5 | 2 |
| All | 12 of 100, 7.5 s each | 35 of 100, 2.8 s each |

- Passing the checks is not the same as being good. Some that passed are muddled, from either model.
- Questions built from the passage text (terms, definitions, reasons, formulas, true/false) are instant and go first (D-081). Those were fixed after the first run, so their check on these passages is not blind.
- Kinds with little to build from (scenario, compare) depend on the passage holding the right wording; a set can come out shorter than asked.

## Model choice (not changed)

0.6B stays the default. 0.8B writes usable questions about three times as often and faster, and marks slightly worse; at Stage 6 it also answered tutor questions less often. Using 0.8B for writing questions alone is a choice for the owner. The 2B and Gemma files are GGUF, which the app has no runtime for, so they were not tried.

## Not done

- No answer set reviewed by a person. To do it: fill in the last column of `OWNER_MARKING_SHEET.csv`, then `python tools/owner_marking.py score`.
- No teacher review of questions or rubrics (owner decision).
- No tablet run (Q-048).

## Files

`questions*.jsonl` and `grading*.jsonl` are the raw records; `grading-first*` are the runs before the fix. Rerun with `python tools/eval_questions.py GradingSuiteTest GRADE grading` (or `QuestionSuiteTest QUESTION questions`).
