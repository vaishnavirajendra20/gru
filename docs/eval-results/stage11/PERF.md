# Stage 11 performance (Part 11.3)

**EMULATOR-ONLY.** Measured 2026-12-26 on the Android 37 x86_64 emulator (8 GB, on the development PC). An emulator says nothing about a tablet's speed, heat or battery, so none of this meets a Q6 to Q8 target on the plan's terms; it shows nothing is far from them, and the device round measures them (Q-056).

## Targets

| Target | Asked on a mid tablet | Seen on the emulator | Verdict |
|---|---|---|---|
| Q6 first token of a grounded question | <= 3 s | p50 1.0 s, max 2.0 s (CPU, Qwen3 0.6B, prompts of about 90 tokens) | Not measured on a tablet. The prompts here are far shorter than a real one with passages |
| Q6 sustained rate | >= 8 tokens/s | p50 8.3 to 10.1 tokens/s by kind of task | Not measured on a tablet; little margin even here |
| Q7 keyword search on 10,000 passages | <= 300 ms | p50 13 ms, p95 15 ms | Within |
| Q7 cold start (release build) | <= 3 s | 0.37 to 0.64 s over 7 starts | Within |
| Q7 reader page turn | <= 200 ms | Not timed in this part | Q-037 |
| Q8 indexing | stated per page | 55 passages/s on the search model, about 14 pages/s at 4 passages a page | Stated |

Other figures from the same 10,000-passage library (`LibraryLoadTest`): a query's vector p50 1 ms; vector search over every passage p50 80 ms, p95 156 ms. Loading the tutor model: 8.7 to 10 s. Peak resident memory with it: 1.8 GB (`ModelBenchmarkTest`).

## Tuning

No setting that changes an answer (model, quantization, context budget, retrieval depth, reranking) was changed: nothing measured here gave a reason to, and tier choices need tablet figures.

- **A cache of query vectors was not added.** A query's vector takes 1 to 4 ms.
- **Prompt-prefix (KV) reuse was not used.** It was not checked whether the runtime offers it, and no first-token figure from a device says it is needed.
- **Reranking stays off**: there is no reranker.
- **Package size**: the 32-bit libraries were dropped (`arm64-v8a` and `x86_64` only), as the app already refuses 32-bit devices. See the size line below.

## To measure on a device

First token and rate with a real grounded prompt on each tier; page turns; frames while indexing (`dumpsys gfxinfo`, Q-021); everything above again.

After limiting the package to 64-bit ABIs the unsigned release APK is 147,085,035 bytes (was 227,620,298).
