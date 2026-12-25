# :core:verification

**Purpose:** Symbolic and numeric engine, step checker, units and the tool-call sandbox.

**Public API:** `VerificationEngine` / `ExactEngine`, `Parser`, `Statistics`, `Matrix`.

**Invariants:** The model proposes, deterministic tools verify. What cannot be computed is refused, never guessed. Pure computation with bounded input; no files, no network.
