# :core:database

**Purpose:** Room database, DAOs, migrations and FTS tables.

**Public API:** `ConversationStore` (`ConversationStore.open(context)` once per process). Room types stay internal.

**Invariants:** The only module that touches Room. Schema export is on (`schemas/`) and every migration has a test (`connectedDebugAndroidTest`).
