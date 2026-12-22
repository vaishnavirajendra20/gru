# :core:device

**Purpose:** Capability probes, thermal/battery/memory watchers and the device tier classifier.

**Public API:** `DeviceMonitor` (`AndroidDeviceMonitor`), `memoryPressureFlow`, `TierResult`, `TierThresholds`, `TierClassifier`. `DeviceProfile` and `DeviceTier` live in `:core:model`. The micro-benchmark comes in Part 2.10.

**Invariants:** Never classify a device by RAM alone; RAM only sets a ceiling and without a benchmark the result is capped at MID and provisional. All thresholds are DRAFT until measured.
