# llama.cpp (T1.5.2)

Status: **PoC built and run on the emulator** (EMULATOR-ONLY). Numbers are in `COMPARISON.md`.

## PoC
`docs/spikes/code/spike-llamacpp/` (throwaway). `assemble.ps1` copies `examples/llama.android/lib` from llama.cpp (MIT, tag b13583, commit 3432cc9) into `C:\gru-src\llama-poc`, outside the repository, and adds our test harness. Build: `gradlew.bat -p C:\gru-src\llama-poc :lib:assembleDebugAndroidTest` with `ANDROID_HOME` set. NDK 29.0.14206865, CMake 3.31.6, ABIs arm64-v8a and x86_64.

## Findings
- The example library declares minSdk 33; our product minSdk is 26 (D-013). Lower values were not tried.
- It hardcodes temperature 0.3 and counts the prompt twice in the length cap. `assemble.ps1` patches both.
- It keeps chat history and has no reset call, so the harness reloads the model for each prompt.
- CPU backends are separate `.so` files, so native libraries must be extracted at install.
- Cancelling the token `Flow` stops generation and the next request works.

## Documented build for the CLI
CMake with the NDK toolchain file, `-DANDROID_ABI=arm64-v8a`, `-DANDROID_PLATFORM=android-28` (doc example), `-DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DGGML_LLAMAFILE=OFF -DLLAMA_OPENSSL=OFF`. The NDK version is not stated. Note the doc example uses API 28, above our minSdk 26, so a minSdk 26 build must be tested.

## Not stated in the pages read (UNVERIFIED)
Vulkan, OpenCL or Hexagon backends on Android; cancellation API; JSON-schema constrained output (GBNF grammars exist, linked but not read); quantisation list; latest release tag; whether the example binding uses JNI.

## What it is for
Fallback runtime if LiteRT-LM fails SPIKE-A thresholds, and the route to GGUF models that have no `.litertlm` build. Keeping it means a native build in our pipeline (NDK, 16 KB alignment, licence report) and more code to maintain.
