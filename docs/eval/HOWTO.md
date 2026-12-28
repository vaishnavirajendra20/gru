# How to evaluate and add datasets

## Run an evaluation

```powershell
powershell -File tools\eval.ps1 -Dataset seed-retrieval/v1 -Component bm25-baseline
```

- Writes `docs/eval-results/<timestamp>-<component>-<dataset>.json` with metrics (mean, 95 percent interval, n), latency percentiles, the fixed seed, component, model and prompt versions, dataset name, version and checksum, sample-size guidance and a seeded sample of record ids for a human audit.
- Compares with `docs/eval-results/baseline/<dataset>-v<N>-<component>.json`. Exit code 0 = pass, 1 = a metric is worse than baseline by more than the tolerance (default 0.02 absolute; lower-is-better metrics are WER, CER, latency), 2 = error. A changed dataset checksum also fails: re-accept deliberately.
- Accept a new baseline only after reading the result: add `-AcceptBaseline`, and record the reason in `DECISION_LOG.md` or `PROGRESS.md`.

## The tutor evaluation

```powershell
python tools/eval_tutor_all.py
```

Runs every tutor suite with the real model on a device or emulator (`GRU_MODELS` holds the model) and fails when a figure is worse than `docs/eval-results/stage5/tutor-baseline.json` by more than one case. Run it on every model, prompt, rule or strategy change. Accept a new baseline with `--accept` only after reading the answers, and record why. The cases are small and project-written: the figures catch regressions, they do not show that the tutor teaches well.

## Statistical hygiene

- Seed is fixed (`--seed`, default 20260101). Do not tune a component on the same set you report on.
- Read `sampleGuidance` and `ci95` before claiming an improvement. Under 30 records is indicative only.
- Synthetic datasets (`synthetic: true`) prove the harness works; they do not prove the product is good. Real-document and human-authored sets matter for claims.
- Unreviewed answer keys (`reviewStatus: UNREVIEWED`) are drafts. A teacher glance is optional but recorded when it happens.

## Add a dataset

1. Pick a task type from `datasets/SCHEMAS.md`. Put files in `datasets/<name>/v1/`.
2. Every record needs `id`, `author` and the required fields. Record who or what authored it (`project:hand-written`, `project:programmatic`, `owner`, `teacher`).
3. Write `manifest.json` with licence (verified), `synthetic`, file hashes and the checksum (see how `tools/gen_seed_datasets.py` computes them, or copy a generated manifest).
4. Add a row to `datasets/REGISTRY.md`.
5. Run `./gradlew :tools:eval:test` (validates every committed seed set) and an eval run.

## Add a component

Implement `Evaluable` in `tools/eval` (id, version, versions map with model and prompt versions, `supports`, `prepare`, `evaluate`) and register it in `defaultComponents()`. Product components later adapt the real pipeline behind the same interface.

## Add a scorer for a new task type

Add a function to `Scorers.forTask` that returns per-record metric values from (record, prediction). Add metrics to `Metrics` with unit tests on tiny known inputs. Higher is better unless the metric name starts with `wer`, `cer` or `latency`.

## Retrieval evaluation suite (Part 3.10)

```powershell
python tools\eval_full.py
```

The app imports, searches and answers on the gold sets on a connected device (or the `Pixel_8` emulator, which it starts), and the harness compares with the baselines in `docs/eval-results/baseline/*-device-replay.json`. It takes about 25 minutes and needs the models in `~/gru-models` (or `GRU_MODELS`). Results, latency, memory and storage are in `docs/eval-results/stage3-suite/`.

`tools/check.ps1` runs it by itself when the parser, chunker, embedder, retriever, prompt, versions, gold sets or scoring code changed (`tools/eval_fingerprint.py`). After a change that is meant to move the numbers, read the answers, then run with `--accept-baseline`. `--retrieval-only` skips the language model and does not satisfy the gate.

## On-device benchmark

```powershell
powershell -File tools\pull_benchmarks.ps1 -Run [-Serial <adb serial>]
```

Installs the `:benchmark` test APK, runs the seed retrieval workload on the device and pulls the result into `docs/benchmark-results/`. Emulator results are labelled `EMULATOR-ONLY` and are never support claims. Model load time, time to first token and tokens per second are `null` until Stage 2 adds a runtime.

## Seed data

`python tools/gen_seed_datasets.py` regenerates the synthetic seed sets deterministically. Do not edit the generated files by hand.
