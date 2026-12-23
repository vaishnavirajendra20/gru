# :ai:ocr

**Purpose:** reads printed English text in a page picture: PP-OCRv5 mobile detection and English recognition (PaddleOCR, Apache-2.0) on ONNX Runtime.

**Public API:** `PaddleOcrProvider` (an `OcrProvider`).

**Invariants:** implements `core:ai-api` only. Both model files are imported by the student (D-018); only the character list ships. No handwriting, no formulas as formulas. Recognised text is untrusted.
