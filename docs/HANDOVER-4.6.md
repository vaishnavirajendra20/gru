# Part 4.6 handover (2026-12-24)

## Where things stand
- Part 4.6 is committed (`3134b96`) and marked `DONE-WITH-LIMITS`. The follow-up fixes of 2026-12-24 (notebooks in
  "Export all", letter boxes on scans, Home buttons on narrow screens, CI, three new tests) wait for the owner to commit.

## Left open
- **Full model evaluation.** On the second PC it is below the stored baseline, with the same 140 answers as the code
  from before 4.3. Run `python tools/eval_full.py` on the first PC (about 20-25 minutes) and commit
  `docs/eval-results/` if it passes. Until then `tools/check.ps1` fails at that step on the second PC.
- **CI.** Check the first GitHub run after the push; it has never got past starting the build.
- A real tablet or phone: `docs/device-queue.md`.

## Next
Part 4.7 is built (D-052). Next is Part 4.8, split-screen study; see `PROGRESS.md`.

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
