# :benchmark

**Purpose:** On-device benchmark runner (plan Part 0.4, T0.4.3). An instrumented test executes the same seed datasets as `tools/eval` (shipped as test assets) and writes a JSON result file to app-private storage: device info, timings, memory, battery delta, thermal state.

**Public API:** none (test-only module). `ModelBenchmarkTest` measures a model (`tools\pull_benchmarks.ps1 -Run -Model <file> [-SoakMinutes 20]`, then `python tools/bench_report.py`). Run with `powershell -File tools\pull_benchmarks.ps1 -Run`; results land in `docs/benchmark-results/`.

**Invariants:** Results are labelled `EMULATOR-ONLY` on emulators and are never support claims; fields that need a model runtime (load time, time to first token, tokens per second) are `null` with a reason until Stage 2 provides one. Never measures on battery claims from a single run.
