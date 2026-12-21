# :tools:eval

**Purpose:** JVM runner for versioned datasets (plan Part 0.4, section 5.12). Loads `datasets/<name>/v<N>/`, runs a component through the `Evaluable` interface, computes metrics, writes `docs/eval-results/<timestamp>-<component>.json` and compares with `docs/eval-results/baseline/`.

**Public API:** `Evaluable`, `Metrics`, `Dataset`, `Runner`, command line `./gradlew :tools:eval:eval -PevalArgs="..."` or `tools\eval.ps1`.

**Invariants:** Fixed seed; every result file records component, dataset, model and prompt versions; a regression beyond tolerance exits non-zero. Reference components here (for example `bm25-baseline`) are stand-ins, not the product pipeline. How to add datasets: `docs/eval/HOWTO.md`.
