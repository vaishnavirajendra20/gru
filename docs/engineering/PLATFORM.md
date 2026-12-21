# Platform decision (Part 1.3)

Decisions D-012 (platform) and D-013 (SDK levels and library versions) in `DECISION_LOG.md`. Master plan section 3.1. Facts below were read from official documentation, Maven metadata or the library files on 2026-12-22; anything not verified is marked UNVERIFIED.

## 1. Platform (T1.3.1)
Android first, Kotlin, Jetpack Compose, Room over SQLite, app-private files, WorkManager for long jobs (master 3.1). Nothing in the product is built for iOS, web or desktop (PRD out-of-scope list).

### Platform-specific code lives behind interfaces
Android-only or vendor-specific code is allowed only in the modules named here, behind interfaces owned by a `core` module (provider names follow `AI_BUILD_PLAN.md` section 8.1; exact signatures are finalised in Parts 1.10 and 2.7), so a different platform or vendor can replace it. The architecture tests already forbid vendor types outside `ai/*`, Room outside `core:database` and file writes outside `core:storage`.

| Interface (owner module) | Android implementation (module) | Why it must be replaceable |
|---|---|---|
| `LanguageModelProvider` (`core:ai-api`, plan 8.1) | LiteRT-LM (`ai:litert`), llama.cpp (`ai:llamacpp`), AICore (`ai:aicore`) | Runtime decided by device measurement (SPIKE-A is queued); a failed check must change a configuration only |
| `EmbeddingProvider`, `RerankingProvider` (`core:ai-api`) | `ai:embedding` | Model and runtime may change |
| `OCRProvider` (`core:ai-api`) | ML Kit text recognition (`ai:ocr`) | Quality unknown until SPIKE-B; fallback engines possible |
| `HandwritingRecognitionProvider`, `MathRecognitionProvider` (`core:ai-api`) | `ai:ink` | SPIKE-C is queued |
| `SpeechRecognitionProvider`, `SpeechSynthesisProvider` (`core:ai-api`) | `ai:speech` | Engine choice per device tier |
| `VerificationEngine` (`core:verification`; see D-009) | in-house engine (`ai:math`) | Decided in D-009; other engines possible |
| `DocumentStore`, `FileStore` (`core:storage`) | app-private files, Android storage APIs | Only module that writes files |
| `Database` access (`core:database`) | Room with the bundled SQLite driver | Only module that touches Room; DAOs are exposed as repository interfaces |
| `PdfRenderer` / page rendering (`core:ingestion` provider, chosen in Part 3.2) | Android PdfRenderer or another renderer | Text selection support differs by Android version (see section 3) |
| `DeviceInfoProvider` (`core:device`) | Android `Build`, `ActivityManager`, `StatFs` | Capability and tier detection (Part 1.4) |
| `JobScheduler` abstraction (`core:ingestion`) | WorkManager | Long, resumable jobs |
| `SecureKeyStore` (`core:backup`) | Android Keystore | Backup encryption keys |
| `Clock`, `IdGenerator` (`core:common`) | system implementations | Testability |

Compose UI code in `feature:*` and `app` is Android-only by design; business logic in `core:*` stays free of `android.*` types where practical (`core:model` is already pure Kotlin/JVM).

## 2. SDK levels (T1.3.2)
| Level | Value | Reason |
|---|---|---|
| compileSdk | 37 (minor 1) | Newest installed platform; needed to compile current AndroidX; set in D-007 |
| targetSdk | 36 (Android 16) | The newest version actually exercised on a device so far (Galaxy M55, Android 16); Android 17 (API 37) was about 1% of devices in October 2026 according to a secondary source; move to 37 when the device round covers it |
| minSdk | **26** (Android 8.0), provisional | Libraries need at least 24; see below. Product reasoning, not a measurement |

### Library minimums (read from the library files or official pages)
| Library | Version | minSdk | Source |
|---|---|---|---|
| LiteRT-LM (`litertlm-android`) | 0.21.0 | 24 | manifest inside the downloaded AAR; the docs page states none |
| WorkManager | 2.12.0 | 24 | AndroidX release notes (API 23 to 24 in 2.12.0); AAR manifest agrees |
| Room | 2.8.5 | 23 | AndroidX release notes (API 21 to 23 in 2.8.0) |
| androidx.sqlite bundled | 2.7.1 | 23 (release notes for 2.6.0) | AndroidX release notes; its native library is verified by the test below |
| ML Kit text recognition v2 (bundled) | 16.0.1 | 23 per docs; AAR manifest says 21 | ML Kit docs page |
| Hilt work | 1.4.0 | 23 | AAR manifest |
| Compose, Navigation, Activity | per `gradle/libs.versions.toml` | below 24 | already building at 24 |
| androidx.pdf (Jetpack PDF) | 1.0.0-beta01, no stable | 28 per alpha18 notes | AndroidX release notes; not used yet |

The highest library requirement is 24, and the app built and merged manifests at 24 with all of them.

### Why minSdk 26 and not 24
- Nothing below Android 8 is a realistic home for an on-device language model plus a stylus study app; raising the floor is free before any release and removes old-API workarounds (notification channels, adaptive icons, `java.time` without desugaring).
- The decision is provisional: Part 1.4 (device tiers) and the device round (Part 11.1) may raise it. No Android version is claimed as supported until tested on a device; today only Android 16 (phone) and Android 37 (emulator) have run the app.
- Not chosen: 28 or higher. It would mainly follow the Jetpack PDF backport floor, but the PDF text pipeline will be our own (SPIKE-B) and does not depend on it.

### Facts that affect later parts
| Area | Fact | Consequence |
|---|---|---|
| SQLite FTS5 | The framework SQLite differs by Android version and FTS5 is not guaranteed there. The bundled driver is probed by `Fts5ProbeTest` (core:database androidTest) | The product uses the bundled SQLite driver, never the platform one, for full-text search (Part 3.6). Probe result in section 4 |
| PdfRenderer | Selection and text APIs arrive with Android 15 (API 35) and S extensions 13; `PdfRendererPreV` exposes the Android 15 APIs on API 30-34; password-protected PDFs need the Android 15 API | Text selection and extraction cannot rely on the platform renderer across 26-34; plan: own text extraction (Part 3.2, SPIKE-B) and use PdfRenderer only for page images |
| 16 KB pages | Android 15+ devices may use 16 KB pages. The 64-bit native libraries of LiteRT-LM and ML Kit OCR are 16 KB aligned (ELF check). The emulator image used here has 16 KB pages | Re-check alignment for every native library added (llama.cpp build in Part 1.5) |
| ML Kit scanner and models | The document scanner downloads models and UI through Google Play services and needs 1.7 GB RAM | The camera-scan feature (F-012) needs Play services; if absent it must say so. The bundled text recogniser has no such dependency |
| Hilt and WorkManager | Verified together: Hilt worker factory, default initializer removed, build and lint pass | See section 4 |

## 3. Cross-platform revisit trigger (T1.3.4)
Re-open the platform decision only if all hold: (1) the Android app passes the Device Validation Round and a beta round; (2) the owner records a decision to serve another platform; (3) an ADR lists which interfaces in section 1 need a second implementation and what the model and runtime options are on that platform. Until then no iOS, web or desktop code is written.

## 4. Skeleton verification (T1.3.3)
Added to the skeleton on 2026-12-22 and checked with `tools\check.ps1` (build, ktlint, detekt, lint, unit and architecture tests, licence report): Room 2.8.5 + KSP + bundled SQLite 2.7.1 (`core:database`, entity, DAO, database, schema export on), WorkManager 2.12.0 + Hilt 2.61 + hilt-work 1.4.0 (`ProbeWorker` in `core:ingestion`, `HiltWorkerFactory` in `GruApplication`, default initializer removed), LiteRT-LM 0.21.0 (`ai:litert`), ML Kit text recognition 16.0.1 (`ai:ocr`). Result: the build passes, 260 licence components, 0 problems. Emulator results (EMULATOR-ONLY) are in `docs/engineering/PLATFORM_RESULTS.md`.
