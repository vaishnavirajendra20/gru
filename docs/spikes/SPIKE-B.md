# SPIKE-B - PDF text extraction and OCR quality

Status: PENDING (real documents HG-0-4-1, then host extraction measurements; device timing queued as Q-003) | Opened: 2026-12-21 | Part 0.5, task T0.5.2
Decision: NOT YET MADE. No numbers exist.

## Question
Can the app extract text, reading order, headings and tables from real school PDFs, and OCR scanned pages, offline and fast enough, and with honest confidence scores?

## Why blocked
The only documents in the repository are six short synthetic texts (`datasets/seed-docs/v1`). They are not PDFs, have no layout, no scans, no equations and no tables. Measuring on them would produce flattering numbers about nothing. Real documents wait on HG-0-4-1.

## Method (when unblocked)
1. Gold set from the approved documents: one text PDF, one scanned PDF, one equation-heavy PDF, one table-heavy PDF (plus a non-English one only if language scope requires it). Ground truth for a sample of pages is typed by hand or by the owner (recorded in the dataset manifest).
2. Candidates to compare (names only; licences and sizes to be verified in Part 1.7, all UNVERIFIED now): the Android platform `PdfRenderer` (renders pages; no text), a PDFBox-based Android port for text extraction, a pdfium-based library, and on-device OCR engines (for example ML Kit text recognition, Tesseract, a LiteRT OCR model).
3. For each document type: extract text, reading order, headings, tables; OCR the scanned pages; time per page on a mid tablet and on the host.

## Metrics
Character error rate of text, reading-order correctness per page, heading detection F1, table cell recall, OCR confidence calibration (does low confidence predict errors), time per page.

## Pass/fail thresholds (set BEFORE running)
| Metric | Go | Go with conditions | No-go |
|---|---|---|---|
| CER, born-digital text PDFs | 2% or less | 2-5% | over 5% |
| CER, clean scanned printed pages (OCR) | 5% or less | 5-10% | over 10% |
| Reading order correct (pages) | 90% or more | 75-90% | under 75% |
| Heading detection F1 | 0.80 or more | 0.60-0.80 | under 0.60 |
| Table cell recall | 70% or more | 40-70% (show tables as images with a warning) | under 40% |
| Time per page on the mid tablet (text / OCR) | 0.5 s / 5 s or less | up to 2x | over 2x |
| Equation-heavy pages | flagged low confidence, never silently garbled | n/a | silent garbling |

## Raw results
None. Blocked.

## Fallback if no-go
Treat hard pages (tables, equations, bad scans) as images with a visible "low confidence" label and let the user ask the tutor about the image region (later, with a vision-capable model), instead of pretending the text is reliable.

## Follow-ups
`docs/human-gates/HG-0-4-1.md`; tablet via `HG-0-3-1`.
