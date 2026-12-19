# Device inventory

Task T0.1.5. Values below were read over adb from the attached device unless marked owner-stated. Unknown values stay `UNVERIFIED`. Never fill in guesses.

## Target tiers (plan section 0 / Part 1.4 to refine)

| Tier | Target RAM | Role in testing |
|---|---|---|
| Entry | about 4-6 GB | Lowest supported experience; proves graceful degradation |
| Mid | about 8 GB | Primary performance target (Q6 targets are for this tier) |
| High | 12-16 GB and more | Upper bound; larger models |
| Stylus | any tier | At least one device needs an active stylus (SPIKE-C, Stage 4 and 8) |

## Owned devices

| # | Model | Type | Chipset | RAM | Storage | Android version | Stylus | Tier | USB debugging works |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Samsung SM-M556B (Galaxy M55) | Phone | Qualcomm SM7450 (platform `taro`), 8 cores, Adreno GPU | Owner says 8 GB; device reports MemTotal ~11.3 GB (UNVERIFIED which is right) | ~223 GB data partition (115 GB used) | Android 16, API 36, arm64-v8a, 4 KB pages | No stylus feature reported | Mid by RAM only; tier not final until measured | Yes (adb `device`) |

## Development host (verified by `tools/env_check.ps1`, see `docs/env/env_report.md`)

| Item | Value |
|---|---|
| OS | Windows 11 Home Single Language |
| RAM | 15.7 GB |
| Emulator image | Android 37 Google Play (16 KB page size) images installed. EMULATOR-ONLY results, never support claims |

## Gap versus tiers

| Tier | Owned | Gap |
|---|---|---|
| Entry | none recorded | Gap |
| Mid | Galaxy M55 phone (8 GB), unmeasured | Partial: it is a phone, not a tablet; fine for first runtime tests, not for tablet UI or thermal claims |
| High | none recorded | Gap |
| Stylus-capable | none | Gap: blocks SPIKE-C (handwriting) |

The purchase / borrowing plan for these gaps is produced in Part 0.3 (T0.3.4) after the owner fills the table. At least one real tablet (mid tier preferred, with stylus) is the minimum to unblock Stage 0 device work.
