# :core:handwriting

**Purpose:** Layout of handwriting, recognition records and solution checking.

**Public API:** `layout()` splits a sheet into lines, side notes and drawings in reading order; `Transcriber` reads chosen strokes on request; `HandwritingRecords` keeps what was read beside the stroke files; `working()` turns a confirmed reading into solution steps.

**Invariants:** Original strokes are immutable. Recognition runs only on request.
