# :core:ingestion

**Purpose:** Import, parsing, OCR routing, structure reconstruction and chunking.

**Public API:** `DocumentImporter` (copy, hash, page text), `PdfTextExtractor` (`PdfBoxTextExtractor`). OCR, structure and chunking come in Parts 2.12 and 3.x.

**Invariants:** Originals are never modified. Imported text is untrusted data.
