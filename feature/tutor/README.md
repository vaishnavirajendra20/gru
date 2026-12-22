# :feature:tutor

**Purpose:** The tutor screens. So far one plain "ask the model" screen (Part 2.4): streamed answer, stop, retry. Conversations (2.5) and grounding (2.14) build on it.

**Public API:** `AskScreen`.

**Invariants:** Talks to `:core:reliability` only; no runtime types. An answer stops when the screen is left or the app goes to the background.
