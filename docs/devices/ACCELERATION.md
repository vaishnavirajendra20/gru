# Hardware acceleration findings (Part 2.8)

No tablet or phone has been measured. Everything below is **EMULATOR-ONLY** and is not a support claim.

## How to measure a device

```powershell
powershell -File tools\probe_acceleration.ps1 -Model C:\gru-models\Qwen3-0.6B.litertlm
```

It runs CPU, GPU and NPU in separate processes, asks three fixed questions greedily, and writes replies, timings, memory, thermal status, battery current and the runtime's own log lines to `docs/benchmark-results/`. Add one section per device here.

## How the app chooses

On the first load it tries the CPU and the GPU with a short question, rejects one that fails or answers wrongly, and takes the GPU only if it is more than 1.2 times as fast. The choice is kept until the system build or the runtime version changes. An accelerator that crashes the app is not tried again. The NPU is not tried: the app ships no vendor libraries.

## Emulator: sdk_gphone16k x86_64, Android 17 (API 37), 2026-12-23

Source: `docs/benchmark-results/acceleration-sdk-gphone16k-x86-64-20261223-0213.txt` (one run; LiteRT-LM 0.21.0, Qwen3 0.6B, context 1024).

| Asked for | Result | What really ran (log) | Load | Time to first token | Decode tokens/s | Test process memory |
|---|---|---|---|---|---|---|
| CPU | works | CPU (XNNPACK) | 8.6 s | 1.7 to 2.7 s | about 4.9 | 2222 MB |
| GPU | load fails (`ModelCorrupt`) | no OpenCL; OpenGL delegate failed with GL_INVALID_ENUM | - | - | - | - |
| NPU | "works" | **CPU, silently**: NPU library not found (`kLiteRtStatusErrorNotFound`) | 2.6 s | 3.5 to 3.8 s | about 4.0 | 2639 MB |

- **Silent fallback:** a successful load does not prove the requested accelerator is used. The runtime offers no way to ask, so only its log shows it.
- A CPU load also logs that GPU libraries were registered; registration is not use.
- Quality parity: CPU and NPU (that is, CPU twice) gave identical replies. GPU parity is UNVERIFIED.
- Load times are not comparable: the CPU run also built the runtime's cache.
- Power and thermal: the emulator reports a fixed battery current and no heat. UNVERIFIED.
- In the app: first load 24.5 s (tries both), second 2.2 s; chose CPU and recorded GPU as failed.
