# Device matrix (T1.4.2)

Rules: never classify by RAM alone (see `TIER_CLASSIFIER.md`). A value is either read from the device by `tools\device_info.ps1` (records in `docs/devices/records/`) or marked `UNVERIFIED` / `NOT MEASURED`. No cell is guessed. Under D-010, real-device measurement happens in the Device Validation Round (Part 11.1); the open gates below are queued, not blocking.

## Target test devices
| Slot | Target | Device | Record | Tier by rules now | Thermal under sustained inference | Status |
|---|---|---|---|---|---|---|
| Entry tablet | about 4-6 GB RAM, arm64 | none owned | none | n/a | NOT MEASURED | OPEN GATE HG-0-3-1 (owner supplies or borrows a tablet), queue Q-008 and Q-012 |
| Mid tablet (primary target, Q6) | about 8 GB RAM | none owned | none | n/a | NOT MEASURED | OPEN GATE HG-0-3-1, Q-008, Q-012 |
| High tablet | 12-16 GB RAM or more | none owned | none | n/a | NOT MEASURED | OPEN GATE HG-0-3-1, Q-008, Q-012 |
| Stylus device (any tier) | active stylus | none owned | none | n/a | NOT MEASURED | OPEN GATE HG-0-3-1, blocks SPIKE-C, Q-004 |

## Devices that exist today
| Device | Kind | Record | Key facts read from the device | Tier by rules | Notes |
|---|---|---|---|---|---|
| Samsung SM-M556B (Galaxy M55) | Phone, Android 16 (API 36) | not yet recorded with `device_info.ps1` (phone attached only for tests; D-010) | From `docs/devices/inventory.md`: Snapdragon SM7450, 8 cores, MemTotal about 11.3 GB (the owner says 8 GB; UNVERIFIED which is right), about 223 GB data, no stylus feature | not classified until Q-008 is run | Phone, so it cannot stand in for a tablet. Thermal NOT MEASURED |
| Pixel_8 AVD, Android 17 (API 37) | Emulator, EMULATOR-ONLY | `records/pixel8-avd-api37.json` | 3912 MB RAM, 4 cores, x86_64 + arm64 translation, 16 KB pages, about 7.5 GB free data, Vulkan 1.4, no battery capacity, stylus flag false, thermal status 0 | below ENTRY thresholds (4 cores); not a test tier | Used only for build and correctness checks. Never a support claim |

## How to add a real device
1. Attach it with USB debugging on. 2. `powershell -File tools\device_info.ps1 -Label <short-name>`. 3. Fill the row above with the values from the record. 4. After Part 1.5, add the sustained-inference thermal numbers (temperature over time, throttling onset, tokens/s drop) from Q-012. 5. Run the classifier (Part 2.10) and write the tier in the row.
