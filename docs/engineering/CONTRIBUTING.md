# Contributing

## Commands

| Task | Command |
|---|---|
| Full check (build, ktlint, detekt, lint, unit + architecture tests, licence report) | `powershell -File tools\check.ps1` |
| Instrumented tests on an attached device | `powershell -File tools\device_check.ps1` |
| Environment check | `powershell -File tools\env_check.ps1` |
| Auto-format Kotlin | `.\gradlew.bat ktlintFormat` |

`tools\check.ps1` must pass before a part is declared DONE.

## Git rules (project policy, plan section 1.4)

- No commit, push, tag, branch or pull request unless the owner asks in chat. The ask is per request.
- Never change git user configuration. Never commit models, signing keys, `local.properties`, `keystore.properties` or private documents.
- Commit message format: `<type>(<scope>): <summary> [P<stage>.<part>]`, with type one of `feat | fix | test | docs | chore | refactor | perf`. Plain text only.
- Stage only the files relevant to the request.

## Reproducible builds

- Every version lives in `gradle/libs.versions.toml` and is pinned exactly. No version ranges, no `+`, no `latest`.
- The Gradle wrapper is pinned with a SHA-256 checksum in `gradle/wrapper/gradle-wrapper.properties`.
- Upgrade deliberately: change one version, run `tools\check.ps1`, record the reason in `DECISION_LOG.md`. Lint's "newer version available" checks are disabled for that reason.
- Bytecode targets Java 17. The Gradle JDK may be newer (this machine uses JDK 25; CI uses 21).
- Release signing: copy nothing into the repository. Put `storeFile`, `storePassword`, `keyAlias`, `keyPassword` in a local, git-ignored `keystore.properties` at the repo root. Without it the release build is unsigned.

## Windows notes

- If Gradle fails to download with "PKIX path building failed", the JVM does not trust the network's certificate. `tools\check.ps1` sets `JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStoreType=Windows-ROOT` for you. For manual Gradle runs set it in your shell first.
- `local.properties` holds `sdk.dir` for this machine and is git-ignored.

## Architecture rules

Module boundaries are in the build plan section 6 and are enforced by `:tools:arch-tests`. To add a module: register it in `settings.gradle.kts`, give it `build.gradle.kts` and `README.md` (purpose, public API, invariants). A failing architecture test fails the build.

## Code standards

Kotlin official style via ktlint (`.editorconfig`), detekt (`config/detekt/detekt.yml`), Android Lint with warnings as errors, Kotlin warnings as errors. UI text lives in string resources only. Logs never contain document text, answers, handwriting or audio.
