# Tier classifier design (T1.4.3)

Code: `core/device` (`DeviceTier`, `DeviceProfile`, `TierClassifier`; unit tests in `TierClassifierTest`). Every threshold is **DRAFT** until measured (Part 1.5, Part 2.10, device round). Tiers are for testing and planning, not support promises (the product specification).

## Inputs (`DeviceProfile`)
Total RAM, RAM available at idle, free storage, CPU core count, 64-bit support, Android API level, whether the platform reports a thermal status, and an optional benchmark score. The collector (Android side, written in Part 2.10) fills it from `ActivityManager.MemoryInfo`, `StatFs`, `Build`, `PowerManager.getCurrentThermalStatus`. `tools\device_info.ps1` records the same facts for the matrix.

## Rules
1. **Unsupported** if the device is not 64-bit, below minSdk 26 (D-013), or has under 3.5 GB total RAM (DRAFT).
2. **RAM sets a ceiling only**: under 6.5 GB ceiling ENTRY, 6.5 to 10.5 GB ceiling MID, from 10.5 GB ceiling HIGH (DRAFT; the marketed 4-6, 8, 12+ GB tiers with room for reported-memory differences).
3. **Other signals can only lower the tier**: idle available RAM under 30% of total, fewer than 6 CPU cores, or under 6 GB free storage each cap at ENTRY.
4. **Benchmark**: the score is tokens per second of the reference micro-benchmark divided by 8, so 1.0 equals the Q6 sustained rate. Below 1.0 caps at ENTRY, 1.0 to under 2.0 at MID, 2.0 or more allows HIGH (DRAFT).
5. **No benchmark yet**: the result is capped at MID and marked provisional. So RAM alone can never produce HIGH.
6. Every result carries reasons so the UI can explain a reduced or disabled feature (master 3B.1).

## Micro-benchmark (to be built with Part 1.5 and 2.10)
Runs once at first launch and again after an OS or model update, on a small fixed prompt with the chosen runtime, off the main thread, cancellable, battery and thermal gated (skipped when hot or under 20% battery). It records tokens per second, time to first token, peak RAM and thermal status before and after. Results are stored locally and are content-free.

## Runtime recommendation (spec)
Output is a `RuntimeRecommendation(runtime, modelId, contextTokens, reasons)` chosen from the tier and the measured throughput, from the set that SPIKE-A is to qualify (LiteRT-LM, llama.cpp, AICore). Until SPIKE-A has real numbers the table is empty and the app offers no model; it never picks a runtime by assumption. Rule order: a runtime that failed its load test on this device is excluded; the largest model whose peak RAM fits within 60% of available RAM (DRAFT) is chosen; if the sustained rate is under 1.0 the next smaller model is chosen. The tier and recommendation are re-checked after thermal throttling is observed.

## Not done here
Real thresholds, the Android collector, the benchmark and the runtime table. They need device runs (Q-008, Q-012) and the runtime prototypes.
