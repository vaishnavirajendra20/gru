# Runtime comparison (T1.5.4, T1.5.5)

Status: **EMULATOR-ONLY results, one run each.** Both runtimes ran the same model family and prompts on the Pixel 8 emulator. No tablet or phone has run either (D-010), so nothing here says how fast a device will be.

## Evidence so far
| Item | LiteRT-LM 0.21.0 | llama.cpp | AICore / Gemini Nano |
|---|---|---|---|
| PoC builds and runs | YES (emulator) | YES (emulator) | NOT BUILT (no listed device owned) |
| Library minSdk | 24 (AAR manifest) | example library declares 33, above our 26 (D-013); lower values not tried | not stated |
| Model format | `.litertlm` | GGUF | none, Google-managed |
| App chooses model | yes | yes | no (stage and preference only) |
| Licence | Apache-2.0 per licence report | MIT per repository | ML Kit terms; 18+ only; no preview use in production |
| 16 KB page alignment | verified, arm64 and x86_64 | verified, arm64 and x86_64 (llvm-readelf) | n/a |
| Backends on Android | CPU, GPU, NPU (documented) | CPU documented; others not stated | system managed |
| Streaming | yes (`Flow`) | yes in example binding | yes |
| Cancellation (emulator) | `Conversation.cancelProcess()` works, 3.4 s to stop | cancelling the `Flow` works, 34 ms to stop | not stated |
| Structured output | no schema mode documented; tool calls use constrained decoding | GBNF grammars exist, not read | experimental |
| Background use | app-controlled | app-controlled | blocked or quota-limited |
| Works with local-first rule | yes | yes | yes, but device-gated and Google-controlled |

## Common benchmark (to run on every available device)
Same protocol for every runtime, same prompts as SPIKE-A (`docs/spikes/SPIKE-A.md`): 10 prompts, 10 consecutive runs, greedy sampling, 256 new tokens maximum.
Metrics: load time; time to first token; decode tokens per second (count real tokens, not stream chunks; the SPIKE-A harness counts chunks and must be fixed to count tokens before the run, otherwise llama.cpp and LiteRT-LM are not comparable); prefill speed; peak RAM; battery percent and temperature before and after; thermal status over a 10-minute sustained run; OOM kills; JSON validity of the two structured prompts; cancellation test (cancel after 20 tokens, then start a new request, then check memory is released); constrained-output test (grammar or schema where the runtime supports it).
Record per device with `tools\device_info.ps1` before and after. Results go to `docs/runtimes/results/<device>-<runtime>.json` and this file. Runs on the emulator are EMULATOR-ONLY and never count towards a tier.
Queue: Q-013.

## Raw results (EMULATOR-ONLY, 2026-12-22)
Files: `results/emulator-pixel8-litertlm.json`, `results/emulator-pixel8-llamacpp.json`.

Setup: Pixel 8 AVD, x86_64, Android 37 image, 4 cores, about 3.8 GB RAM, CPU only, 2 threads each, greedy sampling, thinking off, one run of 10 prompts, fresh context per prompt. llama.cpp tag b13583 with `Qwen3-0.6B-Q8_0.gguf` (639 MB); LiteRT-LM 0.21.0 with `Qwen3-0.6B.litertlm` (614 MB). The quantisation of the `.litertlm` file is UNVERIFIED, so the two files may not be equivalent.

| Measure | LiteRT-LM | llama.cpp |
|---|---|---|
| Load time | 2.7 s (compiled cache present; 23.5 s on a first load) | 4.9 s |
| Time to first token, 5 grounded prompts | 9.3 to 14.2 s | 2.4 to 3.6 s |
| Decode tokens/s, 5 grounded prompts | 0.28 to 0.42 | 7.5 to 16 |
| Peak resident memory | 1.21 GB | 1.65 GB (includes repeated reloads) |
| Grounded answers correct (of 5, agent reading) | 5 | 5 |
| Structured prompts valid against schema (of 2) | not judged (cut off; both began by repeating the schema) | 0 (one misplaced the values, one repeated the schema) |
| Next request works after cancel | yes | yes |

Limits of this run:
- Answers were capped at 32 tokens, not the protocol's 256, because LiteRT-LM was too slow to finish otherwise (an uncapped attempt was stopped during the first prompts).
- The caps did not behave alike. LiteRT-LM chunks were cut by the harness, which left no token count for prompts 6 to 10. The llama.cpp example added the prompt length to the cap, so some answers reached 59 tokens. Both faults are fixed in the harnesses; the fixed versions build but have NOT been run.
- llama.cpp token counts include the empty `<think></think>` block.
- One run, so no variance. Battery, thermal behaviour and a 10-minute sustained run were not measured. No constrained-output test was made.
- Why LiteRT-LM is so much slower here is not known. An x86_64 emulator is not an ARM tablet.

Queue: Q-013.

## Recommendation (provisional, D-015)
Primary: LiteRT-LM. Fallback: llama.cpp. Optional: AICore, never primary (device lists, quotas, foreground-only use, 18+ term).

The emulator speed result goes against this choice: llama.cpp was many times faster. LiteRT-LM stays primary for now because of its documented Kotlin API, minSdk 24 and verified 16 KB alignment, and because emulator speed does not predict tablet speed. The llama.cpp example declares minSdk 33. Q-002 and Q-013 decide: if LiteRT-LM misses the SPIKE-A thresholds on the mid tablet, or llama.cpp is clearly faster there too, revisit D-015.
