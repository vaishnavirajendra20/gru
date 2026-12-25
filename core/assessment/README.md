# :core:assessment

**Purpose:** Question generation, rubrics, grading and the Testbook domain.

**Public API:** `TestConfig.problems`, `Preset`, `evidence`, `pastPaper`, `QuestionWriter`, `TestSession`, `Grader`; the domain types are in `core/model` (`Assessment.kt`).

**Invariants:** Answer keys stay hidden until submission unless the student reveals them.
