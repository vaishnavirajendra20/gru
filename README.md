# Local AI Learning Environment

A tablet-first (Android, Kotlin, Jetpack Compose) learning app powered by on-device AI. Students import their own books and notes and get source-grounded explanations, hint-first tutoring, generated tests with feedback, handwriting analysis on request, editable diagrams, voice interaction and long-term learning memory, all working offline.

| File | Purpose |
|---|---|
| `AI_Local_Learning_Environment_Master_Plan.txt` | Product specification (v2.1). Read-only source of truth for what to build. |
| `AI_BUILD_PLAN.md` | Execution plan for AI agents: 12 stages, 122 parts, in order. |
| `PROGRESS.md` | Live progress tracker. |
| `DECISION_LOG.md` | Decisions and their evidence. |
| `AGENTS.md` / `CLAUDE.md` | Entry points for AI agents. |

Built release-ready for private, on-device study use; no copyrighted material shipped.

## Build and check

```powershell
powershell -File tools\check.ps1          # build, ktlint, detekt, lint, tests, architecture rules, licence report
powershell -File tools\device_check.ps1   # instrumented tests on an attached device
powershell -File tools\env_check.ps1      # verify the development environment
```

See `docs/engineering/CONTRIBUTING.md` for the full workflow. Module layout and dependency rules: `AI_BUILD_PLAN.md` section 6.

Status: see `PROGRESS.md`.
