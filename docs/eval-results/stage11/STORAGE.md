# Stage 11 memory and storage (Part 11.4)

**EMULATOR-ONLY**, 2026-12-26. Sizes on disk are close to what a device would use; memory figures are less so.

## Storage growth

From `LibraryLoadTest`: 20 files, 2,500 pages, 10,000 passages of about 500 characters, four to a page.

| What | Per 100 pages | Note |
|---|---|---|
| Page text, passages and word index | 0.84 MB | in the database |
| Search vectors | 0.19 MB | in the database; only with the search model |
| Page pictures on screen | 0 | rendered when shown, kept in a bounded memory cache, never written |
| Originals | the file's own size | the student's content; never removed by cleanup |
| Handwriting | 20 bytes a pen point | a heavily written page of 40,000 points is about 0.8 MB (calculated from the file format, not measured) |
| Backup | about the originals, notes and database together | one file where the student chooses; models are not in it |

Deleting the files of that library took the database from 25 MB back to 3 MB, so the space is returned without a separate vacuum job; none was added.

The app package: 32-bit libraries were dropped, which removes about 77 MB of the 218 MB release package.

## Cleanup

Only derived or temporary data is removed. Nothing the student made is touched.

| Left behind | Removed |
|---|---|
| Half-written files | at start (`ensureLayout`) |
| Folders of deleted documents | at start (`sweepOrphans`) |
| Scanned pages of an abandoned scan | after a day |
| The camera's own copy of a photo | as soon as it has been read (new) |
| The database copy of a backup cut short | at the next start (new) |

**A data-loss bug was found and fixed here:** the start-up sweep took `documents/incoming/`, where scanned pages wait for their import, for a deleted document's folder and removed it. A scan whose import had not finished when the app closed lost its pages. A test now holds it.

**Not cleaned:** a picture stays on disk after its block or page is deleted, so that an earlier version of the page can show it; it goes when the notebook is deleted. After a page is deleted no version can show it any more (`docs/REVISIT.md`).

## Memory

| Situation | Memory (PSS) |
|---|---|
| Release app just started | 37 MB |
| 10,000-passage library, after searching | 68 MB, level over 200 more searches |
| With the search model | 126 MB; 109 MB after releasing it |
| With the tutor model (peak resident) | 1.8 GB |
| Debug app, every main screen opened, eight times over | 186 MB, level (185 to 187); no old activity held |

The last row is `LeakStressTest`, the leak check in place of LeakCanary (no new dependency). It covers screens and activities, not native memory in the model runtimes over hours; that is Q-057.
