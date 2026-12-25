# :core:memory

**Purpose:** Memory manager with write and retrieval pipelines and provenance.

**Public API:** `SessionManager` (start, resume, list, clear and export conversations) and `ContextBuilder` (recent messages plus a rolling summary within the model's window). `LearningMemory` writes and recalls preferences, goals and checked mistakes (Part 5.9); `PreferenceExtractor` finds them by rules. Concept mastery comes in Part 10.1.

**Invariants:** Room is the single source of truth. The model never owns memory. A summary never deletes messages.
