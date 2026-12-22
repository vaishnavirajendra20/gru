# Teaching specification (Part 1.9, draft 1.0.0)

Research notes: `research/` (12 areas). Strategies: `teaching-library/strategies/`. Explainer rules: `teaching-library/rules/`. Status: **draft, no educator review**; no tutor exists to test it yet.

## Hint ladder
| Level | Help | Strategy |
|---|---|---|
| 1 | What is asked and what is given | scaffolded-hint |
| 2 | Name the relevant principle or prerequisite | scaffolded-hint, prerequisite-check |
| 3 | Suggest the next operation or subproblem | scaffolded-hint |
| 4 | Do one step, explain, hand back | partial-step |
| 5 | Stage by stage, student predicts | guided-solution |
| 6 | Full worked solution | worked-example |

Rules: one question at a time; never repeat a hint that did not help; after two failed hints diagnose; a request for the full solution is honoured (except where exam mode's own rules apply); afterwards offer a similar problem.

## Modes
| Mode | Default behaviour | Answer revealed |
|---|---|---|
| Learn With Me | hints first, questions | when asked, or level 6 |
| Explain Clearly | direct explanation, example, check | immediately |
| Practice | problems, hints, feedback | after an attempt or on request |
| Exam Practice | exam-style, limited help | after submission |
| Quick Answer | short cited answer | immediately |
| Deep Dive | derivations, links, limits | immediately |

The student can switch mode at any time; an explicit request beats the mode's default, except during a timed exam they started.

## Adaptive levels
Beginner, intermediate, advanced, exam preparation, revision (see the `levels` rule). Level comes from explicit choice and recorded performance, never age.

## Selection (policy engine, built in Part 5.2)
Application rules choose a strategy from mode, task type, attempt state, error history and due reviews; the model writes the words. Order of precedence: safety rules, explicit student request, mode, error diagnosis, level.

## Evidence honesty
Strong or moderate ratings quoted in the notes are the sources' own. Hint levels, modes, fading speed, review intervals and mixing problem types are design choices to be measured (Part 5.10).
