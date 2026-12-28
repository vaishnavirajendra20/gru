# UX specification: Gru

Part 1.2, task T1.2.1. Sources: master plan sections 13, 1A.4, 7; `docs/PRD.md`; `docs/features/FEATURES.md` (F-IDs). Scope: senior secondary, maths/physics/chemistry, English only (D-003, D-004).
Status: DRAFT. Decisions marked **[DECIDED]** are made now; items marked **[VERIFY]** are checked in the emulator walkthrough (section 12) or queued for the device round (D-010) in `docs/device-queue.md`. No real tablet or student has been involved yet.

## 1. Design principles
1. **Select, then act.** The core interaction is select text in the reader, then pick an action from a toolbar (Explain, Test, Visualize, Expand, Shorten, Ask AI). Everything else supports it.
2. **The book stays visible.** The tutor never replaces the reader; on tablets they share the screen.
3. **Hints before answers.** The tutor panel shows a hint ladder; "Show answer" is always available but one step away.
4. **Sources are always shown.** Every AI answer shows citations that jump to the cited page.
5. **AI content is visibly separate** from the student's own notes and from source text (different colour band and label).
6. **Nothing happens by surprise.** Handwriting is read only when asked; the app never goes online; no streaks or pressure mechanics.
7. **Honest states.** Loading, empty, error and "cannot run on this device" are designed screens, not afterthoughts.

## 2. Window size classes and layout rules **[DECIDED]**
Layout follows window width, not device type, so split-screen and multi-window work (F-081).

| Class | Width | Typical case | Navigation | Reader + tutor |
|---|---|---|---|---|
| Compact | < 600 dp | phone, narrow split-screen | Bottom bar (4 items + More) | Tutor opens as a full-height bottom sheet over the reader |
| Medium | 600-839 dp | tablet portrait, half-width split | Navigation rail (icons + labels) | Reader and tutor share the width (reader about 55%, tutor about 45%) when the tutor is open; the tutor never covers the selected text. Closing the tutor gives the reader the full width |
| Expanded | >= 840 dp | tablet landscape | Navigation rail | Reader (about 60%) and tutor (about 40%) side by side, draggable divider, both always visible |

Height rules: when height < 480 dp (landscape phone, small split) the toolbar moves to a single row and the tutor input collapses to one line.
Orientation and window-size changes keep the scroll position, selection, open panel, conversation and unsent text (state saved with `rememberSaveable`/ViewModel, not recreated; finding W-01 shows the prototype lost it).
System bars: content respects status, navigation and cutout insets; headers are never drawn under the status bar (finding W-07).

## 3. Navigation map **[DECIDED]**
Top-level destinations (master 13.1). The rail/bar order is the order below.

| # | Destination | Purpose | Main features |
|---|---|---|---|
| 1 | Home | Dashboard | F-080 |
| 2 | Library | Import, folders, search, reader entry | F-010 to F-016 |
| 3 | Notebook | Stylus notes, text, images | F-040 to F-044 |
| 4 | AI Tutor | Full-screen conversation, voice, diagrams | F-021 to F-029, F-045 to F-053 |
| 5 | Testbook | Tests taken, attempts, mistakes | F-030 to F-038 |
| 6 | Progress | Revision, flashcards, planner, mastery | F-055 to F-064 |
| 7 | Settings | Models, memory and privacy, accessibility, backup | F-003, F-070 to F-073 |

Compact bottom bar: Home, Library, Tutor, Progress, **More** (Notebook, Testbook, Settings). Medium/expanded rail shows all seven.
Second-level screens: Reader (opened from Library, Home or a citation), Test session, Test results, Diagram view, Flashcard session, Model manager, Memory viewer, Backup.
Back behaviour: system back closes the topmost panel/sheet, then the screen, then returns to the previous destination; it never exits from a nested screen in one step. Reader state per document is restored on reopen (page, zoom, open panel).

```
Home --> Reader <--> Tutor panel
Library --> Reader --> Test session --> Test results --> Testbook
Reader/Tutor --> Diagram view
Notebook --> (select handwriting) --> Analyse (on request)
Progress --> Flashcards / Planner / Revision list --> Reader (source page)
Settings --> Model manager / Memory / Accessibility / Backup
```

## 4. Screen inventory
Each screen lists its regions and key states. Empty/loading/error states are in section 9.

| ID | Screen | Content | Features |
|---|---|---|---|
| S-01 | Onboarding / first run | Device check, recommended model, storage warning, import a model from a file, optional skippable preferences; workspace usable while a model imports | F-003, F-004 |
| S-02 | Home | Continue studying, recent documents, current goals, revision due, recent tests, model/offline status, indexing/import status | F-080 |
| S-03 | Library | Grid/list of documents, folders, subject and tag filters, search, import (files, camera scan), indexing status per item, select documents for a question | F-010 to F-016 |
| S-04 | Import / scan | File picker, camera scan with page edges, multi-page, progress, result and warnings | F-010 to F-013 |
| S-05 | Reader | Page view, page/section navigation, search, highlights, annotations, bookmarks, selection toolbar, tutor panel | F-020, F-081 |
| S-06 | Tutor panel / AI Tutor screen | Conversation, teaching mode selector, hint ladder, citations, follow-up, mic, clear/export | F-021 to F-029, F-050 to F-053 |
| S-07 | Test setup | Source (selection or document), type (MCQ / written), count, difficulty | F-030 |
| S-08 | Test session | One question at a time, timer (past-paper only), type or handwrite answer, integrity banner | F-031 to F-036 |
| S-09 | Test results | Score summary, per-question list of wrong and missed points, mistake categories, save, reattempt | F-037, F-038 |
| S-10 | Testbook | Saved tests, attempt history, filters, reattempt, recommended revision | F-038 |
| S-11 | Notebook list and page | Notebooks, pages, pen/eraser/highlighter, lasso select, text and images, link to source page, "Analyse selection" | F-040 to F-044 |
| S-12 | Diagram view | Native editable graph, node detail with source link, edit labels/links, switch diagram type | F-045 to F-048 |
| S-13 | Progress | Mastery by concept, misconceptions, revision due, analytics | F-056, F-057, F-060, F-064 |
| S-14 | Flashcards | Card session, source link, rate recall | F-061 |
| S-15 | Study planner | Exam date, plan blocks, countdown | F-062 |
| S-16 | Settings | Sections: Models, Memory and privacy, Accessibility, Backup and restore, About | F-003, F-070 to F-073 |
| S-17 | Model manager | Catalogue, installed models, sizes, compatibility, recommended, install from file, remove | F-003 |
| S-18 | Memory viewer | Preferences, profile, evidence; correct or delete each; export, clear | F-070, F-071 |
| S-19 | Backup and restore | Create encrypted backup, restore, migration steps | F-072 |

## 5. Reader and tutor workflow (the core screen) **[DECIDED]**
### 5.1 Reader
- Page area with continuous scroll; page indicator and jump-to-page; search field; table of contents drawer; bookmarks.
- Text selection by long-press and drag handles (finger or stylus). Scanned pages use OCR text regions; if OCR confidence is low the selection shows a "low confidence" hint instead of failing silently.
- **Selection toolbar** floats above the selection (below it if there is no room) and does **not** move the text underneath (overlay, not inline; finding W-03). Single row, in this order: **Explain, Expand, Shorten, Ask AI, Test, Visualize**, then a "more" overflow (Highlight, Note, Copy). On Compact width the first three actions are shown and the rest go to the overflow menu; nothing is cut off at the edge (finding W-04).
- Highlight colours (4) and a note anchor; annotations are an overlay and never modify the original file (master 2.5).
- Tapping a citation chip in the tutor scrolls the reader to the page and flashes the cited passage.

### 5.2 Tutor panel
- Header: two rows when the panel is narrower than 480 dp. Row 1: title and a Close icon button. Row 2: **teaching mode selector** as a segmented control (Guided hints, Quick answer) and an overflow menu (depth: Beginner, Intermediate, Advanced; clear conversation; export). Nothing wraps or is clipped at any width (finding W-06).
- Body: messages. Each AI message has: answer text, **citation chips** (page numbers), a small label "From your book" vs "Explanation" for source-backed vs model-written text, and action row (Follow up, Simpler, Deeper, Make test, Draw).
- **Hint ladder:** in Guided mode the tutor shows "Hint 1 of 4" with "Next hint" and "Show answer". The answer appears only after the last hint or on request (F-023, F-024).
- Verified results show a "Checked" badge; unverified numeric answers show "Not verified" (F-029).
- Input row: text field, mic button (push to talk), send. Streaming shows tokens as they arrive with a **Stop** button.
- Honest states inside the panel: "I could not find this in your library" (abstention), "This model is not installed", "Not enough memory to run the model".

### 5.3 Layouts
**Expanded (landscape tablet):** `[rail] [reader 60%] [tutor 40%]`, divider draggable between 35% and 70%. Selection toolbar action puts the result in the tutor panel at once.
**Medium (portrait tablet, half-split):** `[rail] [reader 55%] [tutor 45%]` when the tutor is open, `[rail] [reader full]` when closed. The reader resizes (it is not covered), and the selected paragraph is scrolled into view above or beside the panel. Changed after the walkthrough: an overlay hid the selection (finding W-02).
**Compact:** reader full screen; tutor is a bottom sheet with three heights (peek one line, half, full) that the student can drag. Selection toolbar action opens the sheet at half height and the reader scrolls so the selected passage stays visible above the sheet (finding W-05).
**Reader + notebook split:** user can swap the tutor panel for a notebook page (same divider) on Expanded width (F-081).

## 6. Touch, stylus and keyboard **[DECIDED]**
### 6.1 Touch
- Minimum touch target 48 x 48 dp with 8 dp spacing; toolbar icons 48 dp. Text at least 16 sp body, 14 sp secondary.
- Gestures: pinch zoom, two-finger scroll in notebook, single-finger scroll in reader. No gesture is the only way to do something (every gesture has a button).
- Long-press selects text; double-tap selects a word; no accidental destructive tap (delete asks to confirm).

### 6.2 Stylus
- Pen writes, finger scrolls and zooms (default); a setting allows finger drawing. Palm rejection relies on the platform's stylus/touch distinction **[VERIFY, device]**.
- Stylus button or double-tap on the pen toggles pen and eraser; hovering shows a cursor on devices that support hover **[VERIFY, device]**.
- Tool strip: pen, highlighter, eraser (stroke and area), lasso, colour, thickness, undo, redo. Strokes are saved continuously; closing the app never loses ink (F-040).
- "Analyse selection" appears only after the student lassos handwriting and taps it; nothing is recognised automatically (F-041).
- Stylus target: written answers have a large writing area with ruling optional; ink latency target is set after SPIKE-C (not claimed now).

### 6.3 Keyboard (physical keyboard or on-screen)
| Shortcut | Action |
|---|---|
| Ctrl+F | Search in document |
| Ctrl+E | Explain selection |
| Ctrl+Shift+E | Expand selection |
| Ctrl+Shift+S | Shorten selection |
| Ctrl+K | Focus the Ask AI input |
| Ctrl+T | Make a test from the selection |
| Ctrl+B | Toggle tutor panel |
| Ctrl+Z / Ctrl+Y | Undo / redo (notebook) |
| Tab, arrows, Enter | Move focus and activate; all controls reachable; focus ring always visible |
| Esc | Close the top panel or sheet |
The on-screen keyboard resizes the window (adjustResize); the tutor input stays above it.

## 7. Accessibility **[DECIDED]**
Master 1A.4: supports are settings, not diagnoses. The app never infers or labels a learning disability (F-073).

| Area | Requirement |
|---|---|
| Screen reader | Every control has a content description; reading order matches visual order; the tutor message list announces new messages; citation chips announce "Page N, button"; diagrams provide a text outline alternative |
| Text scaling | Layouts work at 200% font scale; no text is clipped or overlaps (verified on emulator at 1.0, 1.3, 2.0) |
| Contrast | At least 4.5:1 for body text, 3:1 for large text and icons; a **high-contrast** theme; light, dark and system themes; colour is never the only signal (icons and labels accompany colour) |
| Dyslexia-friendly option | Settings: a dyslexia-friendly typeface (an open-licence face, chosen in Part 4.9), wider letter and line spacing, left-aligned text without justification |
| Reduced clutter | One setting hides secondary actions, collapses the dashboard to "Continue" and "Revision due", and removes decorative elements |
| Reading support | Text-to-speech with word highlighting (F-052), adjustable speed |
| Short sessions | Optional gentle session timer with break suggestion; adjustable pacing; no streaks or guilt messages |
| Motion | Respect the system "remove animations" setting |
| Touch alternatives | Every stylus or gesture action has a button and keyboard equivalent |

## 8. Visual design rules **[DECIDED]**
Material 3 (already in the app), a fixed warm palette with a terracotta accent and serif headings (D-125). AI content uses a tinted band and an "AI" label; source quotes use a quote style with the page number; the student's notes use the plain surface colour. Icons always carry a text label on rail and toolbar except where the space is under 48 dp wide. Corner radius 16 dp on cards, standard elevation. No dark patterns: no streak counters, no guilt notifications.

## 9. Empty, loading and error states **[DECIDED]**
| Situation | What the student sees |
|---|---|
| Empty library | Illustration-free message "Add your first book", Import and Scan buttons |
| Importing | Progress with page count, cancel, and "you can keep using the app" |
| Indexing | Per-document progress chip; the document is readable while indexing; search/AI show "still indexing" with an estimate |
| No model installed | The workspace works; AI buttons show "Install a model to use this" linking to the model manager |
| Model importing | Progress, resume, cancel; storage note |
| Model loading | Skeleton bubble "Getting the tutor ready"; first token progress |
| Generating | Streaming text with Stop |
| Source has no answer | "I could not find this in your library." plus offers: widen to other documents, answer without a source (clearly labelled) |
| Low memory or unsupported device | Plain explanation of what cannot run and what still can; never a silent switch to the cloud (F-002) |
| Corrupt or unreadable file | Which file, what failed, how to retry or remove |
| Out of storage | Amount needed, what can be cleared |
| Test with no connection loss | Not applicable (offline); autosave of answers every few seconds |
| App killed mid-test or mid-index | Resume prompt on next launch (F-019) |
| Crash | Restart restores the last reader position and unsent text |

## 10. Flows (task level)
| Flow | Steps |
|---|---|
| Explain a passage | Open document, long-press text, drag handles, tap Explain; tutor shows answer with citations; tap a citation to jump |
| Ask a question | Open tutor, type or hold mic, receive answer with citations; follow up |
| Take a test | Select text, tap Test, choose type/count/difficulty, answer, submit, read the wrong and missed list, save to testbook |
| Draw a concept map | Select a topic, tap Visualize, view, edit a label, save to the notebook |
| Handwritten solution check | In notebook, lasso the solution, tap Analyse, review flagged uncertain regions, read the step check |
| Revise | Progress, due topics, open a flashcard, rate, jump to source |

## 11. Requirements from this spec for later parts
Reader: 4.3, 4.5, 4.8; Tutor: 5.1, 5.7; Notebook and stylus: 4.7, 8.1; Accessibility: 4.9; Test screens: 7.1, 7.7, 7.9; Diagrams: 9.6; Settings: 2.9, 10.1. Navigation behaviour in 3 is validated in Part 4.9.

## 12. Walkthrough findings (T1.2.4)
Method: the prototype (`docs/prototypes/reader-tutor`) was installed on the Android emulator (EMULATOR-ONLY, Pixel 8 profile, Android 37) and the screen size was overridden to a tablet landscape (1280x800 dp), tablet portrait (800x1280 dp) and a phone (412x915 dp). The developer walked the flow select a paragraph, choose Explain or Ask AI, read the answer, use the hint ladder. Screenshots: `docs/prototypes/reader-tutor/screenshots/`. This was a self-review, not a student test; students and a real tablet are queued (Q-009, Q-010).

| ID | Layout | Finding | Severity (1-4) | Triage | Spec change |
|---|---|---|---|---|---|
| W-01 | all | After a window-size change the selection, tutor conversation and open panel were lost | 3 | fix in Part 4.3 | Section 2: state survives size and orientation changes |
| W-02 | medium | The tutor overlay covered the selected paragraph and half its toolbar | 3 | spec changed | Medium is side by side (sections 2 and 5.3) |
| W-03 | all | The selection toolbar was inline and pushed the text down, so the page jumped | 2 | spec changed | Toolbar floats as an overlay (5.1) |
| W-04 | compact | The six actions did not fit; Test and Visualize were cut off at the edge | 3 | spec changed | Three actions plus overflow on compact (5.1) |
| W-05 | compact | The half-height tutor sheet hid the lower half of the selected passage | 2 | spec changed | Scroll selection above the sheet; draggable sheet (5.3) |
| W-06 | medium | Tutor header too crowded at 45% width: "Quick answer" clipped, "Close" wrapped; the input box wrapped to two lines | 2 | spec changed | Two-row header and overflow menu (5.2) |
| W-07 | all | The page header was drawn under the status bar | 2 | fix in Part 4.1 | System-bar insets (section 2) |
| W-08 | expanded | Expanded landscape works: rail, reader 60% and tutor 40% all readable, citation chip and hint ladder (Hint 1 of 4, Next hint, Show answer) clear | - | validated | none |
| W-09 | compact | Bottom bar with four items plus More works at 412 dp | - | validated | none |
| W-10 | all | Selecting by tapping a paragraph is a prototype shortcut; the real long-press word selection with handles is not tested here | - | VERIFY in Part 4.3 | none |

Not covered (needs a real tablet, a stylus or students): ink and palm rejection, hover, real touch-target comfort, one-handed reach, readability at arm's length, split-screen with other apps, TalkBack and font scaling (TalkBack and 200% text are checked on the emulator in Part 4.9). Each is queued in `docs/device-queue.md` (Q-009, Q-010).

## 13. Navigation validation status
Navigation map (section 3): validated for structure by the walkthrough on three window sizes (rail on medium and expanded, bottom bar with More on compact). The "More" item on compact hides Notebook, Testbook and Settings; whether students find them is a usability-test question (task T7 area), queued with the student sessions. The tablet layouts for reader plus tutor are decided in sections 2 and 5.3.
