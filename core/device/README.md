# :core:device

**Purpose:** Capability probes, thermal/battery/memory watchers and the device tier classifier.

**Public API:** `DeviceTier`, `DeviceProfile`, `TierResult`, `TierThresholds`, `TierClassifier` (pure Kotlin rules; design in `docs/devices/TIER_CLASSIFIER.md`). The Android collector that fills `DeviceProfile` and the micro-benchmark come in Part 2.10.

**Invariants:** Never classify a device by RAM alone; RAM only sets a ceiling and without a benchmark the result is capped at MID and provisional. All thresholds are DRAFT until measured.
