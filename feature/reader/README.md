# :feature:reader

**Purpose:** The pages of one imported PDF beside a chat about it (Part 2.15). Highlights and annotations come later.

**Public API:** `ReaderScreen`, `DOCUMENT_ID`.

**Invariants:** Depends on core modules only. A reply that has not passed the citation checks is only ever shown as a labelled draft, and is dropped if it fails.
