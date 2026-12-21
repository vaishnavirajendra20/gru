# Part 1.3 results (EMULATOR-ONLY unless stated)

Environment: Android emulator Pixel_8 AVD, Android 37 (API 37), 16 KB page size, run 2026-12-22 with `tools\device_check.ps1 -RequireDevice`. Not a real device; no claim about any physical tablet or the Galaxy M55.

| Check | Result |
|---|---|
| `Fts5ProbeTest.bundledSqliteSupportsFts5` (bundled SQLite 2.7.1: create an FTS5 table, insert, MATCH query) | PASS |
| `Fts5ProbeTest.reportFrameworkSqliteFts5Support` (platform SQLite) | `FRAMEWORK_FTS5=false SDK=37` on this emulator image |
| `MainActivitySmokeTest` with Hilt, `HiltWorkerFactory`, WorkManager default initializer removed | PASS |
| All other instrumented modules (empty or skeleton tests) | PASS, build successful |
| Host: `tools\check.ps1` at minSdk 26 (ktlint, detekt, lint with warnings as errors, unit tests, architecture tests, licence report 260 components, 0 problems) | PASS |
| 16 KB alignment of native libraries (ELF program headers) | LiteRT-LM arm64-v8a and x86_64: 16 KB aligned. ML Kit OCR bundled arm64-v8a and x86_64: 16 KB aligned. The 32-bit builds of ML Kit show a larger alignment value and are not shipped for tablets targeted here (arm64) |
| sqlite-bundled native library alignment | NOT CHECKED (the library was resolved but not found as a loose .so in the cache); it ran correctly on the 16 KB emulator |

What this does not show: that LiteRT-LM or ML Kit run correctly (they are only linked, not executed; SPIKE-A and SPIKE-B stay queued as Q-001 to Q-003), behaviour on other Android versions, or WorkManager job execution on a device (the worker is a placeholder).
