# Part 1.6 handoff: candidate language models

Status: **FINISHED** on 2026-12-22. See `SHORTLIST.md` and D-016. The notes below are the record of the work in progress; "Left to do" is complete except the untested high-tier models.

## Done
- T1.6.1: candidate facts below (read from Hugging Face on 2026-12-22).
- T1.6.2 (partly): task set and runner in `docs/spikes/code/model-eval/run_eval.py`; results for the models in the table.
- Downloads approved by the owner in chat on 2026-12-22: "for now small and mid later the rest". Five files downloaded, SHA-256 verified (`downloads.json`).

## Left to do
1. Run the task set on `Qwen3.5-2B-Q4_K_M` (was running when stopped; nothing saved) and `gemma-4-E2B-it-Q4_K_M`.
2. Read the raw answers before trusting the scores. Only the Qwen 2.5 3B maths marking has been checked by hand, and it was wrong until fixed. Question quality is not judged (only form).
3. T1.6.3: speed, RAM, battery and thermal per tier need devices (D-010). Queued as Q-014. Quantization: compare the two Qwen3 0.6B columns.
4. T1.6.4: write `docs/models/SHORTLIST.md` per tier with licence verdicts, add a decision to `DECISION_LOG.md`, mark the part in `PROGRESS.md`, run `tools/check.ps1`.
5. High tier (Qwen3.5 4B, Gemma 4 E4B) not downloaded; the owner must approve it first.

## Hand-check of raw answers (second session)
Read a sample of the five saved result files. Fixed in `run_eval.py` and re-marked with `--rescore`:
- Hint leaks written in LaTeX were marked as passing (for example `a = 5 \text{ m/s}^2`). Now: Qwen3 0.6B Q4 6/8, Qwen3.5 0.8B 6/8, the others 8/8.
- A correct `\pm 3` was marked wrong (LFM2.5 maths solve is now 19/20).
- New row `refusedAnyWordingWhenUnanswerable` counts refusals in the model's own words: LFM2.5 9/20, Qwen2.5 3B 20/20, Qwen3 0.6B 4/20 (Q4 and Q8), Qwen3.5 0.8B 12/20. Some of these refuse and then still answer from general knowledge, so read it next to `abstainWhenUnanswerable`, not instead of it.
Still to keep in mind when reading the table: `groundedCorrect` is a word-overlap match (lenient), `questionsWellFormed` checks form only, grading over-awards in several models, and Qwen3 0.6B Q4 often writes the placeholder `Final: <answer>` although its working is right. The table below holds the pre-correction scores for hints and maths.

## How to run
Needs Python and Ollama. Model files are NOT in git: fetch them again from the repositories and revisions in `downloads.json` (ask the owner first). Qwen3 0.6B Q8 is from `Qwen/Qwen3-0.6B-GGUF` (approved in Part 1.5).

    echo "FROM C:/gru-models/<file>.gguf" > Modelfile
    ollama create gru-eval-<label> -f Modelfile
    python docs/spikes/code/model-eval/run_eval.py gru-eval-<label> <label>

On the PC used (RTX 3050 4 GB), Qwen 2.5 3B took about 15 minutes.

## Results so far (HOST-ONLY, one run, greedy)
Task set and answer keys were written in the project and are UNREVIEWED; samples are small. `wrongAbstention`, `abstainWhenUnanswerable` and `gradingFalseFull` count how often that thing happened (lower is better for the first and last).

| Task (passed/total) | lfm2.5-1.2b-q4km | qwen2.5-3b-q4km | qwen3-0.6b-q4km | qwen3-0.6b-q8 | qwen3.5-0.8b-q4km |
|---|---|---|---|---|---|
| instructions | 10/10 | 8/10 | 10/10 | 9/10 | 10/10 |
| groundedCorrect | 18/20 | 8/20 | 20/20 | 20/20 | 20/20 |
| groundedCitation | 5/20 | 9/20 | 16/20 | 14/20 | 20/20 |
| abstainWhenUnanswerable | 1/20 | 20/20 | 1/20 | 2/20 | 8/20 |
| wrongAbstention | 0/20 | 12/20 | 0/20 | 0/20 | 0/20 |
| jsonPrompted | 33/50 | 30/50 | 3/50 | 35/50 | 27/50 |
| jsonConstrained | 50/50 | 50/50 | 49/50 | 50/50 | 50/50 |
| mathsSolve | 18/20 | 20/20 | 16/20 | 20/20 | 17/20 |
| mathsFindError | 6/10 | 8/10 | 3/10 | 5/10 | 5/10 |
| hintsNoLeak | 8/8 | 8/8 | 7/8 | 8/8 | 7/8 |
| questionsWellFormed | 10/10 | 7/10 | 3/10 | 2/10 | 5/10 |
| gradingPoints | 22/27 | 23/27 | 22/27 | 18/27 | 21/27 |
| gradingFalseFull | 4/12 | 0/12 | 1/12 | 1/12 | 5/12 |
| summary | 6/6 | 6/6 | 6/6 | 4/6 | 5/6 |
| multiturn | 6/6 | 5/6 | 4/6 | 3/6 | 4/6 |
| english | 5/5 | 5/5 | 5/5 | 5/5 | 5/5 |

## Candidates
Context is the base model's `max_position_embeddings`. Size is the GGUF Q4_K_M download unless noted.

| Model | Licence | Context | Size | LiteRT-LM build seen | Notes |
|---|---|---|---|---|---|
| Qwen3 0.6B | Apache-2.0 | 40960 | 397 MB (Q8 639 MB) | yes | |
| Qwen3.5 0.8B | Apache-2.0 | 262144 | 533 MB | yes | vendor states 201 languages |
| LFM2.5 1.2B | LFM Open License 1.0 | 128000 | 731 MB | yes | commercial use not licensed at USD 10M annual revenue or more |
| Qwen2.5 1.5B | Apache-2.0 | 32768 | 1117 MB | yes | not tested |
| LFM3 1.7B | LFM Open License 1.0 | 262144 | 1100 MB | yes | same revenue limit; not tested |
| Qwen3.5 2B | Apache-2.0 | 262144 | 1281 MB | yes | vendor states 201 languages |
| MiniCPM5 2B | Apache-2.0 | 131072 | 1616 MB | yes | not tested |
| Qwen2.5 3B | Qwen Research License: non-commercial only | 32768 | 2105 MB | not checked | already on the PC; reference only, do not shortlist for release |
| granite 4.0 micro | Apache-2.0 | 131072 | 2100 MB | yes | not tested |
| Gemma 4 E2B | Apache-2.0 (model card) | 131072 | 3107 MB | yes | check whether any prohibited-use policy also applies (UNVERIFIED) |
| Qwen3.5 4B | Apache-2.0 | 262144 | 2741 MB | yes | high tier, not downloaded |
| Phi-4-mini | MIT | 131072 | 2492 MB | yes | not tested |
| Gemma 4 E4B | Apache-2.0 (model card) | 131072 | 4977 MB | yes | high tier, not downloaded |
| Gemma 3 1B | Gemma terms, gated download | not read | 806 MB | not checked | not considered for that reason |

The tests use GGUF files; the app's primary runtime (D-015) uses `.litertlm` files, which may be quantized differently.
