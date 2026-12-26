# :feature:voice

**Purpose:** The microphone button for question boxes.

**Public API:** `VoiceInput`; the app puts it into screens through their `LocalMic`.

**Invariants:** Depends only on core modules. Nothing heard is sent without the student pressing send.
