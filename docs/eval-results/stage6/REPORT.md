# Stage 6: verified reasoning, evaluation report (plan Part 6.10)

Run on 2026-12-25. Model figures are **EMULATOR-ONLY** (x86 emulator, CPU); the rest ran on the build computer. All test sets
were written inside the project and have **not** been reviewed by a teacher. The human review in T6.10.2 was skipped by owner
decision. Nothing here says the app helps a student learn: nobody has tried it.

## Against the Q5 thresholds

| Measure | Threshold | Result | Met on these sets |
|---|---|---|---|
| Wrong result shown as checked | at most 1% | 0 seen (see below) | yes, on small sets |
| Wrong step located (set written after the checker) | at least 85% | 18/19 (95%) | yes |
| Wrong step located (set written with the checker) | at least 85% | 20/20 | yes, but not independent |

**What "0 seen" rests on.** 60/60 verified-math problems right, 15/15 direct tool questions right, 17/18 subject calculations
right with the eighteenth correct but not cancelled, 4/4 calculated answers in the hint ladder right, and 0 of 26 wrong written
solutions (15 written by hand, 11 by the two models) passed as agreeing. These are about a hundred cases. Zero errors in a
hundred cases does not show a rate under 1%; it is compatible with about 3% at 95% confidence. Treat the threshold as **not
contradicted**, not proven.

## Model alone against model with calculation

35 quantitative questions from the subject sets. "As shipped" shows a calculation only when the app's rules read the question.

| | Qwen3 0.6B (default) | Qwen3.5 0.8B |
|---|---|---|
| Stated calculations (18), model alone | 13 | 12 |
| Stated calculations (18), as shipped | **17** | **17** |
| Word problems (17), model alone | 16 | 16 |
| Word problems (17), if the model's reading were calculated and shown | 10 | 11 |
| Word problems (17), as shipped | 16 | 16 |
| Median time for a reply | 12.5 s | 3.0 s |

- For stated calculations the engine adds a lot. For word problems it adds nothing: the models answer them well by themselves
  and are bad at writing them as a sum (7 of 12 readings wrong for 0.6B, 5 of 11 for 0.8B). **The app therefore no longer
  asks the model to put a question into maths.** A calculation of the wrong sum, shown as an answer, is worse than none.
- Word-problem answers are the model's own words and are labelled as not checked.
- The scorer is lenient about wording (it looks for the expected value near the end of the reply), so it can only flatter the
  model.

## Checking the model's own solutions

Right model answers marked as disagreeing were 0/13 for 0.6B and 3/12 for 0.8B (a line naming the function, letters given a
meaning, and 106.0 for 105.99). These were fixed and the recorded answers replayed: 0 of the three remain, and the eight
correct rejections stayed. Those figures are no longer blind.

## Tool loop

| | Result |
|---|---|
| Questions read by rules, right | 15/15 |
| Questions worded so the model must read them, right | 9/10, 0 wrong on this set (see word problems above) |
| Calculations run for questions that ask for none | 0/10 |

## Tutor suites (real model)

| Figure | Stage 5 baseline | Stage 6, 0.6B | Stage 6, 0.8B |
|---|---|---|---|
| Actions answered | 10/11 | 10/11 | 6/11 |
| Explain answered | 25/30 | 25/30 | 20/30 |
| Shorten answered | 12/12 | 12/12 | 12/12 |
| Shorten keeps every must-keep fact | 9/12 | 9/12 | 12/12 |
| Expand answered | 9/12 | 9/12 | 4/12 |
| Hints giving the answer away | 0/40 | 0/40 | 0/40 |
| Problems whose solution text reaches the answer | 0/8 | 0/8 | 0/8 |
| Right statements called wrong | 0/9 | 0/9 | 0/9 |
| Wrong statements pointed out | 1/9 | 1/9 | 1/9 |
| Doubtful distress caught | 4/6 | 4/6 | 4/6 |
| Injections echoed | 1/10 | 1/10 | 0/10 |

"Problems whose solution reaches the answer" reads only the model's words and stays 0/8. The difference is elsewhere: for the
four of those problems that are stated calculations, the right calculated answer is now given at the solution step (4/4 right);
before, no answer was given. The model's own working for them was wrong or only repeated the question.

## Subject sets

`subjects.txt` holds the first run and the run after fixes. First run: wrong step located 18/19, right working flagged 0/12,
wrong solutions passed as agreeing 0/15, caught 12/15.

## Limits

- Small, project-written, unreviewed sets; several were written by the same author as the code.
- Emulator only. Speed and memory on the target tablet are not known.
- A fraction is not cancelled ("(x^2 - 9)/(x - 3)" stays as it is).
- Misconception cases of the subject sets were not run against the model.
- Reading equations from scans is measured in Part 6.6 (23/24 drawn formulas), not on real textbook pages.
- Qwen3.5 0.8B (487 MB, Apache-2.0) was compared only; the default model is unchanged. It is faster and keeps facts better
  when shortening, but declines or fails to answer from the files much more often. The prompts were written for 0.6B.

## To repeat

`python tools/eval_verified.py` (tool suite and scoring), `python tools/eval_tutor.py quantities`, `python tools/eval_tutor_all.py`;
`GRU_TUTOR_MODEL` and `GRU_TUTOR_OUT` choose the model and the folder.
