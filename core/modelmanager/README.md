# :core:modelmanager

**Purpose:** Gets a language model onto the device and into the runtime: licence acceptance, file import, checks, load, unload and removal.

**Public API:** `ModelManager`, `ModelStatus`, `ModelState`, `compatibilityError`.

**Invariants:** A model is loaded only after licence, size, device, storage and checksum checks pass. A rejected import never replaces an installed file. Nothing is downloaded (D-018).

`ModelLifecycle` (Part 2.6) is the single owner of the model in memory and is the `LanguageModelProvider` the rest of the app sees: one request at a time; unloads on idle, memory pressure and critical heat; loads again on the next request.

The first load on a device tries each accelerator and keeps the fastest working one (`AcceleratedLoader`, D-026).
