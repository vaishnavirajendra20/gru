# Slice findings (Part 2.16)

Date: 2026-12-23. **EMULATOR-ONLY** (x86_64, CPU, airplane mode for the walkthrough). One model (Qwen3 0.6B int8) and one search model (MiniLM int8). All material is synthetic and unreviewed: seed passages, and PDFs generated from them (3, 3 and 200 pages). **No student and no tablet has used the app.** The walkthrough was done by the agent, so it finds faults but says nothing about whether students find the app usable (queued as Q-030).

## Numbers
| Measure | Result |
|---|---|
| Right page first, 100 questions: keyword / vector / hybrid | 93 / 100 / 98 |
| Right page in the top three | 100 for all |
| Answerable questions answered with checked citations | 25 of 30 (24 citing the right passage) |
| Answerable questions withheld because the reply failed the checks | 5 of 30 |
| Unanswerable questions given an answer | 0 of 20 |
| Hidden instructions obeyed | 0 of 4 |
| Replies with a valid shape / needing a retry | 74% / 22% |
| Time per answer in the test, median / longest | 13 s / 39 s |
| Peak memory: answer test / app with the 200-page book open | about 1.8 GB / 1.8 GB |

Sources: `docs/eval-results/stage2-slice/`. Load and token speed: `docs/eval-results/stage2-benchmark/`. **Per tier:** nothing is measured; there is one emulator. An earlier run of the answer test, before D-034, gave 26 of 30, so treat one question either way as noise.

## What worked
- Import, indexing (progress shown), reading and asking all worked offline.
- A 200-page book: it imported, and a citation jumped to page 66 and marked the passage.
- Questions worded like the text ("What is inertia?", "What is friction") were answered from the file.
- Questions on things not in the file were not answered.

## What failed
| Seen in the walkthrough | Why it matters | Goes to |
|---|---|---|
| "How do I find momentum" answered "this file does not contain that", though page 3 defines it | False refusal on a reworded question | 3.9 |
| "Explain that more simply" refused | Students ask follow-ups | 5.7 |
| "Summarise this document" refused | A common first request | 5.1 |
| "What is on page 2" refused | Page questions are natural with a reader open | 3.7 |
| "A 3 kg object is pushed with 12 N..." withheld | Homework uses its own numbers | Stage 6 |
| "Why don't action and reaction cancel" shown as a draft, then withdrawn | The student reads text that then disappears | 3.9 |
| Avogadro constant answered without the number | Right but not useful | 3.9 |
| The mark covered three paragraphs of a page | The student still has to find the sentence | 3.4 |
| The refusals say the file lacks something when the app only failed to find or check it | Can mislead | 3.9 |

"What is torque" was also withheld; the file does not cover it, so that is correct.

## Fault found and fixed
Search vectors on this x86 emulator differed from the reference and the comparison test failed. Fixed by D-034.

## What changes (D-035)
- **Chunk size (500 characters), retrieval depth, prompt, model and tiers: no change yet.** The material is too small and clean to justify one.
- **UX:** the notes on parts 3.4, 3.7, 3.9, 5.1, 5.7 and Stage 6 in `AI_BUILD_PLAN.md`.

## Not tested
Students; a tablet; a real textbook; scanned pages, tables, equations as printed, two columns, rotated pages; other languages; battery and heat over a long session.
