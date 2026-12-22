# Human gates

Some work needs a person: real tablets, owner decisions, approved downloads, the signing key. Procedure source: `AI_BUILD_PLAN.md` section 3.

## Procedure

1. The agent creates `docs/human-gates/HG-<stage>-<part>-<n>.md`: what is needed, why, exact steps for the human, what to paste back, which tasks stay blocked.
2. The task is set to `BLOCKED-HUMAN` in `PROGRESS.md` and the owner is told in chat.
3. The agent continues with tasks that do not depend on the gate. A part is not DONE while a blocking gate is open.
4. When the human supplies results they are recorded in the gate file, sanity-checked, and the task is unblocked. Resolved gate files are deleted once recorded in `PROGRESS.md`.
5. Emulator numbers never stand in for real-device numbers in a support claim; they are labelled `EMULATOR-ONLY`.

## Gate types

| Type | Meaning |
|---|---|
| HG-DEVICE | A physical tablet must run something. DEFERRED and NON-BLOCKING (D-010): queued in `docs/device-queue.md`, run once in the Device Validation Round (Part 11.1) |
| HG-OWNER | A product decision only the owner can make |
| HG-ASSET | Owner provides or approves documents, models or datasets |
| HG-STUDENTS | Informal testers (owner and friends) try the app. DEFERRED and NON-BLOCKING (D-010): final tester round, Part 11.10 |
| HG-EXPERT | Optional teacher review; never blocks |
| HG-ACCOUNT | Accounts and the release signing key; the agent never creates these |

Agents never download models, datasets or large files and never install system software without the owner's clear yes.

## Template

```
# HG-<stage>-<part>-<n> - <title>
Type: HG-... | Status: OPEN | Opened: YYYY-MM-DD
Blocks: <task ids>
Needed / Why / Steps for the human / Paste back / Result
```

## Open gates

| ID | Type | Title | Blocks |
|---|---|---|---|
| HG-0-3-1 | HG-OWNER | Budget, devices and time availability | nothing now; needed before the Device Validation Round (Part 11.1) |
| HG-0-5-1 | HG-OWNER | Approve model downloads for SPIKE-A | SPIKE-A, Part 1.5 |
| HG-0-4-1 | HG-ASSET | Real seed documents with licences | T0.4.4 real documents; Part 0.5 SPIKE-B inputs |
| HG-1-5-1 | HG-OWNER | Approve downloads (NDK, CMake, llama.cpp, models) for the llama.cpp PoC | nothing now; owner to confirm the approval |
| HG-1-8-1 | HG-OWNER | Keep or remove ML Kit (it adds INTERNET and usage reporting) | nothing (CLOSED: removed, D-018) |
| HG-1-10-1 | HG-OWNER | Approve the technical specification | nothing (CLOSED: approved) |

## Planned gates, Stages 0-1

| Part | Type | What is needed |
|---|---|---|
| 0.3 | HG-OWNER | Budget, time, device purchases |
| 0.4 | HG-ASSET | Seed documents with verified licences |
| 0.5 | HG-DEVICE, HG-OWNER | Run spikes on a real tablet; approve model downloads |
| 1.1 | HG-OWNER | Subjects, language, feature scope, app name |
| 1.2 | HG-STUDENTS | A few testers try the tablet experience |
| 1.4-1.6 | HG-DEVICE | Device tiers, runtimes and models measured on tablets |
| 1.7 | HG-ASSET | Model/dataset download approvals |
| 1.8 | HG-OWNER | Confirm offline and safety requirements |
| 1.9 | HG-EXPERT (optional) | Teacher glance at teaching methods |
| 1.10 | HG-OWNER | Technical specification approval |
