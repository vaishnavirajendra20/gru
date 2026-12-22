# Technical specification (Part 1.10)

Version 1.0, 2026-12-22. **Approved by the owner 2026-12-22 (HG-1-10-1).**

| Topic | Document |
|---|---|
| Product requirements and features | `PRD.md`, `features/FEATURES.md`, `features/QUALITY_TARGETS.md` |
| Tablet experience and prototype | `ux/UX_SPEC.md`, `prototypes/reader-tutor/` |
| Architecture and flows | `architecture/ARCHITECTURE.md` |
| Provider interfaces and errors | `architecture/INTERFACES.md` |
| Data model and deletion | `data/DATA_MODEL.md`, `data/DELETION.md` |
| Platform and runtimes | `engineering/PLATFORM.md`, `runtimes/` (D-015, provisional) |
| Models | `models/SHORTLIST.md` (D-016), `models/SPECIALIZED.md` (D-017), provisional |
| Devices and features per tier | `devices/MATRIX.md`, `devices/FEATURE_MATRIX.md`, `devices/TIER_CLASSIFIER.md` (no real devices yet) |
| Teaching | `teaching/SPEC.md`, `../teaching-library/` (draft, unreviewed) |
| Offline, privacy, safety, security | `requirements/OFFLINE_PRIVACY.md`, `safety/`, `SECURITY.md`, `licences/` |
| Risks and acceptance | `RISKS.md`, `ACCEPTANCE.md` |

## Changes to later parts (T1.10.7, D-019)
- 2.2/2.3: first confirm the chosen models run as `.litertlm`, with constrained output; otherwise use the llama.cpp fallback.
- 2.9, 11.2: file import only, no download service.
- 3.2: PaddleOCR on ONNX Runtime with deskew and word-spacing handling.
- 3.8/3.9: abstention threshold from dense or reranker score, not the fusion score.
- 7.2: validate generated questions (unique options, key checked against the source).
- 8.2: handwriting recognition starts from no candidate; it may end in "type or confirm".
- After Stage 2: one optional try on the owner's phone to catch speed or quality problems early (the owner decides).

## Known gaps
Nothing is measured on a tablet; handwriting has no recogniser; teaching rules have no educator review; datasets are synthetic.
