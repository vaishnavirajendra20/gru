# Risk register (Part 1.10, T1.10.5)

Owner: "agent" builds mitigations; "owner" decides or supplies. Review at every stage gate. L = low, M = medium, H = high.

| # | Risk | Level | Mitigation | Owner | Check point |
|---|---|---|---|---|---|
| 1 | Tablet hardware limits (no tablet yet) | H | tiers, small models, one model loaded, early try on the phone after Stage 2 | owner, agent | 2.10, 11.1 |
| 2 | Local model weaker than cloud models | H | narrow tasks, retrieval, checks, constrained output | agent | 2.16, 5.10 |
| 3 | Hallucinated document answers | H | citations, quote check, abstention from scores | agent | 3.10 |
| 4 | Wrong long-answer grading (over-awarding seen: up to 5 of 12) | H | rubric points shown, conservative scoring, review sample | agent | 7.10 |
| 5 | Handwriting recognition: **no candidate, text or maths** | H | keep strokes; type or confirm; research or train in 8.2; decide then | agent, owner | 8.2 |
| 6 | Tutoring annoying or ineffective | M | modes, hint ladder, direct-answer override; try with students | agent, owner | 5.10 |
| 7 | Memory noisy or contradictory | M | provenance, confidence, supersede, user control | agent | 10.1 |
| 8 | Irrelevant retrieval | M | hybrid search, structured chunks, fixed evaluation | agent | 3.10 |
| 9 | Index or migration failure | M | originals authoritative, rebuildable indexes, migration tests | agent | 11.8 |
| 10 | Scope too large (about 420 estimated sessions) | H | strict order, core loop first, defer extras | owner | every gate |
| 11 | Wrong numbers presented as right | H | maths engine, verified labels (engine exists only as spike code) | agent | 6.10 |
| 12 | Unreliable structured output (3 to 42 of 50 unconstrained) | M | LiteRT-LM `ResponseFormat` constrains the shape (seen on emulator); content can still be wrong; validate and retry | agent | 2.7 |
| 13 | Core loop not good enough, found late | M | vertical slice in Stage 2 | agent | 2.16 |
| 14 | No real learning gain | M | tester round, delayed checks | owner | 5.10, 11.10 |
| 15 | Licence or copyright problem (Gemma policy point open) | L | inventory, check before catalogue | agent | 11.7 |
| 16 | Segment or language mismatch | L | decided: senior secondary, English | owner | - |
| 17 | Prompt injection from documents | M | data not instructions, no powerful tools | agent | 11.7 |
| 18 | Overpromising on weak devices | M | feature matrix, visible reduced features | agent | 11.9 |
| 19 | Poor-scan OCR loses word spaces | H | deskew, upscale, word splitting; real-scan test | agent, owner (files) | 3.2 |
| 20 | Fully offline: user must copy large model files (0.5 to 3 GB) | M | clear import screen, checksum, help text | agent | 2.3, 2.9 |
| 21 | Model formats: tests used GGUF, runtime uses `.litertlm` | H | runtime and constrained output shown with Qwen3-0.6B only; get the shortlisted models as `.litertlm` and re-measure quality | agent | 2.3 |
| 22 | Datasets synthetic, unreviewed | M | real documents (HG-0-4-1), teacher review | owner | 3.10 |
