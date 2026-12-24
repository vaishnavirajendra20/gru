# Part 4.6 handover (2026-12-24)

## Where things stand
- Parts 4.4 (`1e62853`) and 4.5 (`d62bf32`) are committed. **Part 4.6 is written but not committed.**
- 4.6 passes build, ktlint, detekt, lint, unit and architecture tests, and its emulator tests (EMULATOR-ONLY).
- `PROGRESS.md` still says 4.6 `IN_PROGRESS`, only because its full model evaluation had not finished when this was written.

## Remaining for 4.6, in this order
1. **Full model evaluation.** It was started and left running on the first PC. To see whether it finished:
   ```
   python tools/eval_fingerprint.py
   ```
   - "Evaluation baseline matches the code": it finished. It only records that after all three sets pass.
   - "out of date": it did not finish or did not pass. Run `python tools/eval_full.py` (about 20-25 minutes; needs
     the models in `~/gru-models`). Do not edit `core/ingestion`, `core/database`, `core/retrieval`,
     `core/reliability` or `ai/embedding` while it runs: the fingerprint is taken from the source when it ends.
2. **Rest of `tools/check.ps1`.** Build, permissions and teaching checks passed. The host retrieval baseline was not
   rerun for 4.6; running the script covers it. If the licence step rewrites `docs/licences/dependencies.md` with only
   line-ending changes, restore it.
3. **Record it.** In `PROGRESS.md` set 4.6 to `DONE-WITH-LIMITS`, drop "Full model evaluation running", and set
   "Current position" to Part 4.7.
4. **Commit (owner only).** Include `docs/eval-results/`: the three 4.5 result files are still untracked, as well as
   anything the 4.6 run adds.

## Not tried
- Saving a chat answer to a notebook (the app on the emulator had no model installed).
- By hand: adding a picture, renaming, moving, deleting, restoring a version, "Export data". Restore, export
  contents and folder removal have tests; adding a picture has none.
- A real tablet or phone: queued as Q-039 (4.5) and Q-040 (4.6).

## Next: Part 4.7, stylus canvas
- Read the Part 4.7 section of `AI_BUILD_PLAN.md`. It needs an ADR for the ink API and has a device gate (deferred by D-010).
- A page is a list of blocks (`BlockKind`, `core/model/Notebook.kt`); ink can be a new kind, or a layer per page.
  Stroke files belong under `StorageArea.NOTEBOOKS`, written through `core/storage` (an architecture test enforces this).
- A new table means database version 16, a migration, its schema JSON, and another full evaluation.
- Carried over to 4.7: PNG page export and stroke export (T4.7.5).

## Where to look (4.6)
- Decisions and limits: D-051 in `DECISION_LOG.md`.
- Database: `core/database/.../Notebooks.kt`, `NoteBlocks.kt`, `NotebookActions.kt`, migration 14 to 15.
- Autosave: `core/storage/.../NoteJournal.kt`, `feature/notebook/.../Autosave.kt`.
- Screens and export: `feature/notebook/`.
- "Save to notebook": `feature/reader/.../ReaderNotes.kt`, `SaveDialog.kt`.
- Tests: `NotebookStoreTest`, `AutosaveTest`, `NotebookExportTest`.

## Build notes for this PC
- Gradle needed, besides `ANDROID_HOME`:
  `JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStoreType=Windows-ROOT -Djdk.net.unixdomain.tmpdir=<home>\.gradle\tmp`.
