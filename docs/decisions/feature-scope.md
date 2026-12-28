# Candidate feature decisions (D-005)

Product specification: section 13A. Owner choice recorded 2026-12-22 (in chat): the four default-in groups are in scope.

| Candidate feature | Decision | Stage / part | Notes |
|---|---|---|---|
| Camera capture and scanning of paper books and board notes | **IN** | Stage 3 extension (Part 3.2) | Reuses the OCR route: page detection, de-skew, multi-page. Needs camera permission only at the moment of use. |
| Flashcards from concepts | **IN** | Stage 10 (Part 10.6 / 10.7) | Source-linked, driven by the revision scheduler. |
| Study planner and exam countdown | **IN** | Stage 10 (Part 10.6) | Local only; no notifications that pressure the student (no streak pressure). |
| Past-paper mode | **IN** | Stage 7 / 10 (Parts 7.6, 10.7) | Student imports their own papers. Timed practice and feedback against their mark scheme. No official board alignment is claimed (D-003). |
| Accessibility supports for learning differences | **IN** | Part 4.9 | Configurable fonts, spacing, contrast, text-to-speech highlighting, short sessions. Never labels a disability. |
| Device migration and encrypted backup | **IN** | Parts 10.1, 11.x | Export/restore with encryption. Full cloud sync stays out. |
| Lecture audio or video import | **DEFERRED** | after first release | Architecture must not block it (provider interfaces). Not built. |
| Teacher or parent mode | **OUT** | none | |
| Web clipping or online sources | **OUT** | none | |

The part numbers above follow the build plan and may shift slightly when Stage 3 and Stage 10 are planned in detail; the decision (in or out) does not.
