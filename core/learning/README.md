# :core:learning

**Purpose:** Mastery evidence, concept graph, revision scheduler and analytics (Stage 10).

**Public API:** `Learning` (keeps the record up to date), `Collector` (what counts as evidence), `Profile` (topics).

**Invariants:** Every claim about the student traces to evidence rows. Only an answer says how well something is known.
No unvalidated percentages. What the student removes is not gathered again.
