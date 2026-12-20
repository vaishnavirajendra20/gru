# :core:storage

**Purpose:** App-private file store: hashing, atomic writes, free-space checks and quota.

**Public API:** none yet (empty module created in Part 0.2).

**Invariants:** The only module that writes files. Originals are immutable once stored.
