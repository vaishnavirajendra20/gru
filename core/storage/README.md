# :core:storage

**Purpose:** App-private file store: hashing, atomic writes, free-space checks and quota.

**Public API:** `FileStore`, `StorageArea`, `StoredFile` (atomic writes, SHA-256, free-space reserve, usage per area).

**Invariants:** The only module that writes files. Originals are immutable once stored.
