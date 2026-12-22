# :feature:tutor

**Purpose:** The tutor screens. So far one plain "ask the model" screen: a conversation with streamed replies, stop and retry, new, resume, export and delete (Parts 2.4, 2.5). Grounding (2.14) builds on it.

**Public API:** `AskScreen`.

**Invariants:** Talks to `:core:reliability` and `:core:memory` only; no runtime or Room types. A reply stops when the screen is left or the app goes to the background, and what was written is kept.
