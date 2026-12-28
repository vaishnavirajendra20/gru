# Redesign plan (all six phases and the remaining screens built)

One look for ages 12 to 18 (D-124). No mascot. Phases 1 to 6 cover Home, Library and Notes; section 6 covers the other screens.

## 1. How the screens are built now
- Jetpack Compose with Material 3. Each screen is in its own `feature` module with a ViewModel.
- Navigation: `app/.../navigation` (side rail on tablets, bottom bar on phones, two panes side by side).
- Theme: `app/.../ui/theme`. Since phase 1, Gru's own warm colours, serif headings and rounded shapes.
- There are no shared cards or spacing values. `ui/common` holds only maths text and a confirm button.
- Home is a grid of plain cards. Library and Notes are vertical lists of cards with text buttons.

## 2. Phases
Each phase ends with a build, all checks and a report, then waits for you.

| Phase | What changes | Database |
|---|---|---|
| 1. Look | A fixed warm palette (light and dark), headings, spacing, card shapes. Replaces wallpaper colours. High contrast, wider spacing and dyslexia font stay | No |
| 2. Home | Greeting, a large Continue studying card, revision topics, goals and tests. Files, models and importing move lower. "Less on screen" still works | No |
| 3. Library | A "recently read" row with cover, title, last page and progress; folders as subject cards; search, import, sort and filters kept | No |
| 4. Notes shelf | Notebooks as hardcovers on shelves with spine names; folders as shelves; a plus slot for a new one; rename, export, move and delete in a menu | No |
| 5. Notebook page | Paper look, ruling that scrolls with the writing, dotted paper, page turning controls | No |
| 6. Study time and goals | Daily time, weekly total and graph, adjustable daily goal, a few achievements | **Yes, ask first** |

## 3. Limits that affect the design
| You asked for | Today | Suggestion |
|---|---|---|
| Writing and typing mixed on one page | A page is a stack of blocks; handwriting opens its own screen | Keep the blocks and style them. True free mixing is a separate, large job |
| Bold, lists and other formatting | Text is stored as plain text | Leave for later |
| Subject cards | No subjects, only folders | Show folders as the cards. Nothing is forced on you |
| Cover colour per notebook | Not stored | Pick a colour from the notebook's id. Choosing your own needs a database change |
| Chapter in "recently read" | Only page and page count are kept | Show page and progress |
| Daily average, weekly graph | Only a total per file of time reading | Phase 6 records time per day, counting reading, writing notes and tests, not the app merely being open |

## 4. Files expected to change
- Phase 1 (done): `app/.../ui/theme/*`, the window colour in `res/values-*/themes.xml`, `ContrastTest`. Shared card and spacing values come with phase 2, their first use.
- Phase 2 (done): `feature/dashboard` (`DashboardScreen`, `Welcome`, strings, tests), `ui/common` (`Space`, `StudyCard`).
- Phase 3 (done): `feature/library` (`LibraryScreen`, `DocumentCard`, `Folders`, `Recent`, `RecentViewModel`, strings). Covers use the PDF drawing already in `core/ingestion`, so nothing had to move.
- Phase 4 (done): `feature/notebook` (`NotebooksScreen`, `Books`, `ShelfRow`, `NotebooksViewModel`, strings).
- Phase 5 (done): `feature/notebook` (`NotePageScreen`, `Sheet`, `Paper`, `PageMenu`, `Blocks`, strings), `core/model` (`PageTemplate`). PDF export is unchanged and draws no ruling.
- Phase 6 (done): `core/database` (`StudyTime`, schema 22), `core/model` (`StudyDay`), `ui/common` (`StudyClock`), `app` (`StudyRecorder`), `feature/dashboard` (`StudyStats`, `StudyCards`, `StudyTimeViewModel`); the reader, notebook page and test screens each mark themselves as study.

Screen tests that look for the old wording or layout are updated with each phase. Tutor, Tests, Diagrams, Progress, Settings and AI models were redesigned afterwards (section 6).

## 6. The remaining screens (owner's brief, built in one pass)
Presentation only: no database, model, teaching or marking change. Shared pieces in `ui/common`: `ScreenHeader` and `readableWidth` (840 dp).

| Screen | What changed |
|---|---|
| Tutor | A welcome with Mathematics, Physics and Chemistry starters and recent conversations when nothing has been said; the student's messages as tinted slips, the tutor's on a sheet; the question box in a card |
| Tests | Test cards with kind, time limit, latest score as a bar, date of each result, and a note when an attempt is unfinished; while taking a test a question map (answered, blank, where you are), the question on a sheet, choices as full-width rows; a calm score card on the result; grouped choices on New test |
| Diagrams | Cards with a small drawing of each diagram and a search by name; the details of a picked box as a rounded bottom panel |
| Progress, Revision, Across your files | One card per entry; each topic's state as a tinted label with its words |
| Settings | Grouped as Appearance, Study preferences, AI and models, Storage and backup, About |
| AI models | The tutor model in use at the top; file particulars behind "Details" |
| Memory, Backup | Cards per entry; "Make a backup" and "Restore a backup" set apart |

Not built, because the app has no such thing: diagram categories, a date of the last backup (it is not kept), a "Younger" and "Older" theme switch (D-124 keeps one look), test subjects (tests have no subject), goals on Progress beyond the exam goals already there.

## 7. Visual design system (owner's specification; all phases built, D-129)

Built in one pass at the owner's request, following the proposals below. Not built: circular progress rings (the bars stayed), an animated change between light and dark, a header search, notifications and a profile.

### What existed before
- Theme: `app/.../ui/theme` holds four colour schemes (warm light and dark, two high contrast), system serif headings, the dyslexia font, wider spacing and shapes of 6 to 28 dp.
- Light or dark: System, Light or Dark in Settings, kept in `DisplayStore`.
- Navigation: a Material rail from 600 dp, a bottom bar below it, seven places. Ctrl with a number follows their order. Progress is opened from Home, not from the rail.
- Shared pieces: `ui/common` (`Space`, `StudyCard`, `ScreenHeader`, `readableWidth`, `SureButton`). No top header, no in-app notifications, no profile, no search across the whole app.

### Proposed answers where the specification and the app differ
| Point | Proposal |
|---|---|
| Younger and older themes | One look, the professional blue one (D-124 stays). Amber for revision reminders |
| White label on dark-theme blue #3B82F6 | 3.7:1, too faint for button labels. Use a dark label on it (5.3:1) |
| Green #16A34A as text on white | 3.3:1. Keep it for bars and icons; a darker green for words |
| Progress in the sidebar | Add it under Practice; Settings moves from Ctrl+7 to Ctrl+8 |
| Header search, notifications, profile | Left out: the app has nothing behind them. Library search stays where it is |
| Sidebar on 600 to 840 dp | Starts collapsed (76 dp); open (260 dp) above that; the choice is remembered |
| High contrast, wider spacing, dyslexia font | Keep working; the dyslexia font replaces Inter when on |

This replaces the warm palette and serif headings of D-125, so it is recorded as a new decision when phase 1 starts.

### Phases (one at a time, each ends with all checks and a report)
| Phase | What changes | Main files |
|---|---|---|
| 1. Theme | Palette, Inter and JetBrains Mono, type sizes, 8 to 12 dp corners, spacing steps, contrast test | `app/.../ui/theme`, `res/font`, window colour, `ContrastTest` |
| 2. Navigation | Dark grouped sidebar that collapses, bottom bar restyle, 60 dp header with the light and dark switch | `app/.../navigation`, `DisplayStore` |
| 3. Shared pieces | Cards with borders, status colours, progress, empty and loading states, search field | `ui/common` |
| 4. Screens | Home, Progress, Settings; then Tutor, Tests, Diagrams | the `feature` modules |
| 5. Library and Notes | New colours and type only; books and shelves stay | `feature/library`, `feature/notebook` |
| 6. Check | Emulator: phone, tablet, dark, large text, high contrast | none |
