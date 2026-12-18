# Team and roles

Part 0.1, task T0.1.1. Scope decision: D-006 (lean build, release-ready, no formal reviews).

| Role | Who | Responsibility |
|---|---|---|
| Owner | The project owner | Product decisions, approves downloads and system installs, owns accounts and the release signing key, supplies seed documents and devices. Only the owner can ask for commits (plan section 1.4). |
| AI builder agents | Coding agents working in this folder | Implementation, tests, evaluation runs, documentation, human-gate files. Follow `AI_BUILD_PLAN.md`. Never invent measurements, never commit unasked, never create accounts. |
| Teacher (optional) | One teacher the owner knows | Reviews a sample of explanations, answer keys and questions. Never blocks a part. |
| Testers (informal) | The owner and a few friends | Try the app on a tablet and say what helps or confuses. No forms or formal study. |

Skills the build needs: Kotlin, Compose, Gradle, Room, Hilt, on-device inference, retrieval and evaluation (agents); real tablet and stylus testing (owner devices, see `docs/devices/inventory.md`).
