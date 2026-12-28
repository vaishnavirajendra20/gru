# :ui:common

**Purpose:** Screen pieces that more than one feature shows.

**Public API:** `MathText`, `StudyCard`, `Space`, `ScreenHeader`, `readableWidth`, `StudyClock` with `CountsAsStudy`.

**Invariants:** Depends on core modules only. Reads and writes no data: `StudyClock` hands the time it counts to the app.
