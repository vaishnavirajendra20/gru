# Resource plan (T0.3.4)

What the project needs from the owner by stage: devices, accounts, people and money. Prices are `UNVERIFIED`: the agent does not invent them. The owner decides what to buy, borrow or skip in `docs/human-gates/HG-0-3-1.md`. Timing comes from `docs/PLAN_SCHEDULE.md` (sessions from project start; first needs shown below).

## 1. Devices by stage

Owned today (from `docs/devices/inventory.md`): Samsung Galaxy M55 phone (SM-M556B, Snapdragon 7 Gen 1, Android 16, no stylus, RAM 8 GB per owner / ~11.3 GB reported, UNVERIFIED). The Windows host runs an emulator (EMULATOR-ONLY, never a support claim).

| Need | First needed by | Why | Minimum acceptable | Status |
|---|---|---|---|---|
| Mid-tier Android tablet (about 8 GB RAM), USB debugging | Part 0.5 (SPIKE-A, B) and Part 1.4 | The product is for tablets; thermal, screen and memory claims need one | Borrowed or bought; the M55 phone covers first runtime tests only | GAP |
| Stylus-capable tablet (active stylus) | Part 0.5 (SPIKE-C), then Part 4.7 | Handwriting, pressure and latency cannot be tested without it | Can be the same device as the mid tablet if it has a stylus | GAP |
| Entry-tier tablet (about 4-6 GB) | Part 1.4 / Part 2.10 | Proves graceful degradation and smaller model choices | Borrow for a day for benchmarks | GAP |
| High-tier tablet (12 GB and more) | Part 2.10 | Upper bound for larger models | Optional; skip and mark the high tier `UNVERIFIED` | GAP (optional) |
| Spare charger, USB-C cable that supports data | Part 0.5 | Reliable adb sessions | Any data cable | owner to confirm |

Rule (D-010): there is no tablet and none is needed until the Device Validation Round (Part 11.1). Until then work uses the host and the emulator, results are labelled accordingly, device checks are queued in `docs/device-queue.md`, and no tablet claim is made. The 'First needed by' column below means: needed at the latest for that round (or for the part named, if the owner wants earlier evidence).

## 2. Accounts and keys (owner only, the agent never creates these)

| Item | Needed by | Purpose | Optional? |
|---|---|---|---|
| GitHub (or other git host) account and remote | any time; Part 0.2 CI is written but not enabled | Run `.github/workflows/ci.yml`, back up the repository | Yes |
| Model hosting for downloads (Hugging Face / vendor sites; no account needed for public models) | Part 1.5 / 2.3 | Download approved models, only with the owner's yes | No |
| Release signing key and developer account | Part 11.10 (HG-ACCOUNT, owner only) | Sign a release APK; Play Store account only if the owner chooses to publish | Play account: yes |

## 3. People

| Role | Needed by | What they do | Blocking? |
|---|---|---|---|
| Owner | every HG-OWNER gate | Decisions, approvals, downloads | Yes |
| Informal testers (owner and friends) | Parts 1.2, 2.16, 4.10, 5.10, 8.10, 9.10, 10.10, 11.10 | Try the app, report issues | Yes, at those parts |
| Teacher (optional) | Parts 1.9, 5.5, 5.6, 5.8, 6.x, 7.x review gates | Glance at teaching behaviour, answer keys, subject rules | Never |

## 4. Budget lines for the owner to approve

| Line | When | Amount |
|---|---|---|
| Mid-tier tablet with stylus (or borrow) | before Part 0.5 | UNVERIFIED, owner to price |
| Entry-tier tablet (or borrow) | before Part 2.10 | UNVERIFIED, owner to price |
| High-tier tablet (optional) | before Part 2.10 | UNVERIFIED, owner to price |
| Play Store developer account (only if publishing there) | before Part 11.10 | UNVERIFIED, owner to price |
| Storage for models and datasets on the dev machine | Stage 1 | Models are several GB each; check free disk before approving downloads |
| Cloud/CI minutes | none planned | CI is free-tier only; no paid service required |

## 5. Time

The schedule gives agent-sessions, not days. The owner's availability decides pace: gates that need a person (devices, testers) have lead times in `docs/PLAN_SCHEDULE.md` section 6. Tell the agent in `HG-0-3-1` how many sessions a week you can run and any hard dates.
