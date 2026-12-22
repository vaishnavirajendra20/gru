# :core:model

**Purpose:** Pure domain types: entities, value objects and contracts shared by all modules.

**Public API:** `AppError`, `ModelAsset`, generation request and event types, `ProviderCapabilities`, `DeviceProfile`, `DeviceTier`.

**Invariants:** Pure Kotlin/JVM. Depends on nothing. No Android, Room or runtime-specific imports.
