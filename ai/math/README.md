# :ai:math

**Purpose:** Reading a printed formula from a picture (plan Part 6.6).

**Public API:** `Pix2TextProvider` (a `MathRecognitionProvider`).

**Invariants:** Implements core:ai-api only. The model files are imported by the user; without them nothing is read
and import carries on with the line reader's text. Handwritten strokes are not read.
