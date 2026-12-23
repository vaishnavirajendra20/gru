# Device queue (decision D-010)

There is no tablet, and the owner does not want to connect devices repeatedly. Every check that needs real hardware or real testers is written here when it is created, and all of them run once, in the **Device Validation Round (Part 11.1)**. Until then results come only from the host and the emulator and are labelled `HOST-ONLY` or `EMULATOR-ONLY`; no support or performance claim is made.

## Rules
- Add an entry the moment you write a device-dependent test, benchmark or spike. Never skip the entry.
- Thresholds are written BEFORE the run and are not changed after seeing results.
- Status: `QUEUED` (ready to run), `PREP` (needs something else first, noted), `PASS`, `FAIL` (fix task opened), `NOT-RUN` (reason recorded).
- The agent never asks the owner to connect a device before the round. If the owner offers a device earlier, run the whole queue then.
- Keep every runner script working on the emulator so the round is one command: `tools/run_device_queue.ps1` (created in T11.1.5).

## Entry template
| ID | Part | Check | How to run | Threshold | Needs | Status |

## Queue
| ID | Part | Check | How to run | Threshold | Needs | Status |
|---|---|---|---|---|---|---|
| Q-001 | 0.5 SPIKE-A | Qwen3-0.6B on LiteRT-LM: load time, TTFT, decode speed, peak RAM, 10 consecutive runs, CPU then GPU | `powershell -File docs\spikes\code\spike-a\run_spike_a.ps1 -Backend cpu -Runs 10` (then `-Backend gpu -Runs 1`) | `docs/spikes/SPIKE-A.md` table | any device; model at `E:\gru-models\Qwen3-0.6B.litertlm` (approved, verified) | QUEUED (a tablet result is needed for the "mid tablet" rows; phone results are labelled PHONE) |
| Q-002 | 0.5 SPIKE-A | Second candidate `gemma-4-E2B-it.litertlm` (2482 MB) | same runner with `-Model` | `docs/spikes/SPIKE-A.md` | owner download approval (HG-0-5-1 option 2) | PREP |
| Q-003 | 0.5 SPIKE-B | Device timing of PDF extraction and OCR on real documents | to be written with the spike code | `docs/spikes/SPIKE-B.md` | real documents (HG-0-4-1); text-extraction quality can be measured on the host before the round | PREP |
| Q-004 | 0.5 SPIKE-C | Stylus capture fidelity, ink latency, handwriting recognition | to be written with the spike code | `docs/spikes/SPIKE-C.md` | stylus device, handwriting samples | PREP |
| Q-005 | 0.5 SPIKE-D | Android latency and size of the in-house maths engine | to be written (port `docs/spikes/code/spike-d` engine into an androidTest) | warm p99 per problem 50 ms or less | emulator is enough for a first number; device for the claim | QUEUED |
| Q-006 | 0.4 | On-device benchmark of the seed retrieval workload on a real device | `powershell -File tools\pull_benchmarks.ps1 -Run` | on-device recall@5 equals host (1.0); numbers recorded | any device | QUEUED (emulator result exists, EMULATOR-ONLY) |
| Q-007 | 0.2 | App launch smoke test on each tier | `powershell -File tools\device_check.ps1 -RequireDevice` | passes | any device | QUEUED (passed once on Galaxy M55 phone, Android 16, 2026-12-21) |
| Q-008 | 1.4 | Device info record per test device (chipset, RAM, storage, accelerators, thermal support) | `powershell -File tools\device_info.ps1 -Label <name>` (created in Part 1.4) | complete record | each device | PREP |
| Q-009 | 1.2 | Usability sessions with students (about 5) on the reader-plus-tutor prototype or app | follow `docs/research/usability-1/README.md` and `TASKS.md` | SUS reported with n; task success per `TASKS.md`; issues triaged | students, tablet if available | QUEUED (final tester round, Part 11.10) |
| Q-010 | 1.2 | Real-tablet UX checks: touch-target comfort, stylus palm rejection and hover, readability, split-screen with another app, rotation state | manual checklist from `docs/ux/UX_SPEC.md` sections 2, 6 and 7 | each item pass/fail noted | tablet and stylus | QUEUED |
| Q-011 | 1.3 | FTS5 probe and app smoke test on each device and Android version in the test set, to confirm bundled SQLite works and to see which devices lack FTS5 in the platform SQLite | `powershell -File tools\device_check.ps1 -RequireDevice` then read `FRAMEWORK_FTS5` in logcat | `bundledSqliteSupportsFts5` passes on every device | every test device | QUEUED (passed on the Android 37 emulator, EMULATOR-ONLY) |
| Q-012 | 1.4 | Sustained-inference thermal behaviour per tier device: temperature over time, throttling onset, tokens/s drop, over at least 10 minutes | to be written after Part 1.5 (runtime prototype); record with `tools\device_info.ps1` before and after | numbers recorded in `docs/devices/MATRIX.md` | entry, mid, high tablets | PREP (needs Part 1.5) |
| Q-013 | 1.5 | Common runtime benchmark (load, TTFT, tokens/s, RAM, battery, thermal, cancellation, constrained output) for LiteRT-LM and llama.cpp, on every available device | protocol in `docs/runtimes/COMPARISON.md`, harnesses in `docs/spikes/code/spike-a` and `spike-llamacpp` | numbers in COMPARISON.md; SPIKE-A thresholds applied | entry, mid, high tablets | QUEUED (emulator run done, EMULATOR-ONLY) |
| Q-014 | 1.6 | Speed, peak RAM, battery drop and thermal state for each shortlisted language model, per device tier | `benchmark/` runner with each model's `.litertlm` build (to be extended in the round) | SPIKE-A thresholds (`docs/spikes/SPIKE-A.md`) | each device; model downloads approved by the owner | PREP |
| Q-015 | 1.7 | Embedding and reranker latency and peak RAM (all-MiniLM-L6-v2 int8, ms-marco reranker) on ONNX Runtime Android | to be written in Part 2.13 | query embedding 100 ms or less; numbers recorded | any device | PREP |
| Q-016 | 1.7 | Flat int8 vector search over 10k and 100k vectors | port `docs/spikes/code/vector-bench/FlatScan.java` | p95 200 ms or less at 100k | any device | PREP |
| Q-017 | 1.7 | OCR on real scans with PaddleOCR models (accuracy, speed) | to be written | character and word error rates recorded | real scans (HG-0-4-1); any device | PREP |
| Q-018 | 1.7 | Speech: whisper.cpp tiny.en latency and accuracy with real student voices; offline Android voices in airplane mode | to be written | real-time factor under 1.0; numbers recorded | device with microphone | PREP |
| Q-019 | 2.2 | `LiteRtProviderTest` on a real device: answer, stop, length limit, cancel, JSON schema; peak memory and speed (on a 4 GB emulator Android killed the process at about 1.15 GB) | push the model, `gradlew :ai:litert:connectedDebugAndroidTest` | all tests pass; memory and tokens/s recorded | phone or tablet | PREP |
| Q-020 | 2.3 | Model screen on a real device: import from internal storage and from USB or SD, check and load times, cancel during copy, low-storage and low-memory messages | copy `Qwen3-0.6B.litertlm` to the device, then AI models > Import file > Load | loads; times recorded; errors readable | phone or tablet, USB or SD | PREP |
| Q-021 | 2.4 | Streaming and stopping on a real tablet: first-token time, frame times while an answer streams, Stop, background and rotation during an answer | load the model, AI ask screen; `adb shell dumpsys gfxinfo com.gru.app reset`, ask a long question, then `adb shell dumpsys gfxinfo com.gru.app` | feels responsive; 90th percentile frame 32 ms or less (draft); CPU idle within 3 s of Stop | tablet | PREP |
| Q-022 | 2.6 | Model lifecycle on a real tablet: repeated load and unload, Home and return during an answer, real memory pressure, idle unload, memory use of a loaded model | load, ask, Home, return; open large apps; wait 5 min; `adb shell dumpsys meminfo com.gru.app` | no crash; the next question loads again; memory returns to the unloaded level | tablet | PREP |
| Q-023 | 2.8 | CPU, GPU and NPU on each tier device: tokens/s, first token, memory, power, heat over a longer run, same answers, and which one really ran; then the app's own choice | `powershell -File tools\probe_acceleration.ps1 -Model <model>`; then load the model in the app twice | a section per device in `docs/devices/ACCELERATION.md`; no crash; the app picks a working path | each tablet tier | PREP |
| Q-024 | 2.10 | Model benchmark on each tier device, unplugged, with the 20-minute continuous run; then fix the feature matrix, default model and context | `tools\pull_benchmarks.ps1 -Run -Model <file> -SoakMinutes 20`, then `python tools/bench_report.py` | report has REAL-DEVICE rows; Q6 targets judged | tablets of each tier (phone for a first look) | PREP |
| Q-025 | 2.11 | Import real school PDFs on a device: time per page, memory on a large book, protected and scanned files | My files screen | page text readable; no crash; times recorded | real PDFs (HG-0-4-1); any device | PREP |
| Q-026 | 2.12 | Keyword search on a real textbook, on the oldest and newest Android available | search box in My files | known topics found on the right page; headings sensible; results appear without visible delay | real PDFs; any device | PREP |
| Q-027 | 2.13 | Search by meaning on a device: time to prepare a whole textbook, search delay, memory with the model open next to the language model | My files with the search model imported | times and memory recorded; differently worded questions find the page | real PDFs; any device | PREP |
| Q-028 | 2.14 | Grounded answers on a device with a real textbook: time per answer, false refusals, wrong answers | `GroundedAnswerTest`, then the chat of Part 2.15 | times recorded; answers read by the owner | real PDFs; any device | PREP |
| Q-029 | 2.15 | Reader beside chat on a real tablet, internet off: import, ask, tap a citation; page scrolling, memory on a large book, rotation, split screen, indexing progress | My files, Open | answers and marked passage correct; no crash or visible stutter; memory recorded | real PDFs; tablet | PREP |
| Q-030 | 2.16 | Usability session with 3 to 5 students on the slice: import, ask, follow a citation (kit from Part 1.2) | observe, record issues | every student gets a cited answer unaided; issues logged | students (HG-STUDENTS), tablet | PREP |
| Q-031 | 3.1 | Import on a tablet: large real PDF with the app backgrounded and the screen off, restart the tablet mid-import, real Word and slide files, scan pages with the camera | My files | every import finishes or says why; scans straight and readable; memory recorded | real files; tablet with camera | PREP |
| Q-032 | 3.2 | Reading real scans on a tablet: photographed textbook pages, a scanned PDF, pages with equations and tables | Scan pages, My files | character errors against hand-typed text; seconds per page; memory; whether flagged pages are the bad ones | real pages; tablet with camera | PREP |

Entries for later parts are appended by the agent working on them.

## Results
Recorded in each spike/part document and in `docs/device-results/<device>/` (created by T11.1.5). `PROGRESS.md` shows `DONE-DEVICE-PENDING` for parts with queued entries.
