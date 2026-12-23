# Part 4.2 handover (2026-12-24)

The code is committed and pushed: `db6a24d` "Library and folder management". Decisions are in D-047.
`PROGRESS.md` marks 4.2 DONE, but the checks in step 1 have **not** been run on it. Treat it as open until they pass.

## Remaining, in this order

1. **Evaluation and full check (required).** 4.2 changed code the evaluation gate watches (D-045).
   The evaluation run was stopped part way. It needs the models in `~/gru-models` and takes about 25 minutes:
   ```
   python tools/eval_full.py
   powershell -NoProfile -ExecutionPolicy Bypass -File tools/check.ps1
   ```
   Scores should match the baseline. If check.ps1 rewrites `docs/licences/dependencies.md`, look at the diff.
2. **Cross-file question with a model (not tried in the app).** Add the language model in "AI models", import two
   files, open one, pick "Chosen files", ask about the other. The citation should name the other file and tapping it
   should open that file at the page.
3. **Not tried by hand:** rename and move a folder, tag and archive filters, export of a single file, tapping a
   search result, confirming a delete.
4. **Device queue:** add an entry (next number Q-037) for library management, paging and export on a real tablet.

## Already checked (emulator only)

- Database upgrade, delete leaving no rows, folder moves, filters, sorting; first page of 1,500 documents under 10 ms.
- Chosen files limit what is searched; choosing none finds nothing.
- By hand: new folder, file a document with a subject, open the folder, full-text search, both delete warnings, "Export all".

## Where to look

- Database: `core/database/.../LibraryStore.kt`
- Export and leftover-file cleanup: `core/ingestion/.../LibraryExport.kt`, `Orphans.kt`
- Screen: `feature/library/.../LibraryScreen.kt`, `BrowseViewModel.kt`
- Chosen files in chat: `feature/reader/.../ReaderViewModel.kt`
