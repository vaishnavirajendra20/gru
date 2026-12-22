# :core:memory

**Purpose:** Memory manager with write and retrieval pipelines and provenance.

**Public API:** `SessionManager` (start, resume, list, clear and export conversations) and `ContextBuilder` (recent messages plus a rolling summary within the model's window). Longer-term memory comes in Parts 5.9 and 10.1.

**Invariants:** Room is the single source of truth. The model never owns memory. A summary never deletes messages.
