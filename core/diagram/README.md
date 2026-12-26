# :core:diagram

**Purpose:** Diagram schema, validation, layout and extraction.

**Public API:** `Extractor` (ideas and links read from passages by rules).

**Invariants:** Invalid diagrams never reach the renderer. Every link carries the sentence that says it, or is marked as the app's or the student's.
