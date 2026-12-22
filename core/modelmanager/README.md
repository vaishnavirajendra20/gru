# :core:modelmanager

**Purpose:** Gets a language model onto the device and into the runtime: licence acceptance, file import, checks, load, unload and removal.

**Public API:** `ModelManager`, `ModelStatus`, `ModelState`, `compatibilityError`.

**Invariants:** A model is loaded only after licence, size, device, storage and checksum checks pass. A rejected import never replaces an installed file. Nothing is downloaded (D-018).
