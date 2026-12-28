# Gru: complete application guide

Written 2026-12-28 from the source code and project documents on branch `main` (last commit `c26435d`), **including the uncommitted bug fixes in the working copy**.

All testing so far is on the Android emulator and the development PC. **No real tablet, stylus or student has tried the app.** Nothing in this guide is a claim about speed or support on real hardware.

## Contents

1. [What Gru is](#1-what-gru-is)
2. [Getting around](#2-getting-around)
3. [Every screen](#3-every-screen)
4. [Things that can appear on any screen](#4-things-that-can-appear-on-any-screen)
5. [How the AI works](#5-how-the-ai-works)
6. [AI models](#6-ai-models)
7. [Teaching engine](#7-teaching-engine)
8. [Safety](#8-safety)
9. [Data, privacy, backup and deletion](#9-data-privacy-backup-and-deletion)
10. [Architecture and code](#10-architecture-and-code)
11. [Building and testing](#11-building-and-testing)
12. [Measured results](#12-measured-results)
13. [Project status](#13-project-status)
14. [Known problems and limits](#14-known-problems-and-limits)
15. [Where to read more](#15-where-to-read-more)

---

## 1. What Gru is

Gru is an Android tablet app for studying. A student imports their own books and notes and studies them with an AI that runs **on the device**. The app works offline and uploads nothing.

| Item | Value |
|---|---|
| App name | Gru |
| Package id | `com.gru.app` |
| Version | 0.1.0 (version code 1) |
| Platform | Android, minimum SDK 26 (provisional), target SDK 36, compile SDK 37.1 |
| CPU types | `arm64-v8a`, `x86_64` (no 32-bit) |
| Language and UI | Kotlin, Jetpack Compose, Material 3, Hilt |
| Audience | Students 12 to 18, 6th grade and up (D-124) |
| Subjects | Mathematics, physics, chemistry (no named exam board) |
| Languages | English only (interface, documents, tutoring, speech) |
| Users | One role: the student. No accounts, teacher mode or parent mode |

### The owner's requirements

| Requirement | Where it is in the app |
|---|---|
| Runs on the device, offline | No internet permission at all |
| Highlight text, then choose an action | Reader selection toolbar |
| Explain, Expand, Shorten | Reader selection toolbar |
| Tests with multiple choice and written answers, rising difficulty | Tests tab |
| Watch for signs of cheating | Exam mode |
| List what was wrong and missed, saved in a testbook | Test result and Testbook |
| Visual graph for branching topics | Diagrams tab |
| Ask a doubt by microphone; spoken or text answer | Speak button and Read aloud |
| Handwriting, analysed only when asked | Notebook drawing canvas |
| Files analysed and key points remembered | Contents, search index, concepts, memory |

### Teaching principles

- Hints before answers; a direct answer on request.
- Reading is not counted as learning. Only an answer shows how well something is known.
- The app says when your files do not contain the answer.
- Numbers, formulas and citations are checked by ordinary code, not trusted from the model.
- Teaching rules are versioned files built into the app. The model cannot change them.

### Out of scope

Store listing, legal paperwork, formal studies, iOS, web, cloud sync, accounts, teacher mode, web clipping, lecture audio or video import, other languages.

---

## 2. Getting around

### Main navigation

In windows 600 dp wide or more, a dark sidebar (260 dp with names, 76 dp with icons only) under the headings Learning, Practice and System, and a header with the path to the screen and a light and dark switch. The sidebar starts open from 840 dp; the choice is remembered. A file, notebook page or diagram has no header and the sidebar starts closed there. On narrower windows, a bottom bar (only on the main screens, and hidden while the keyboard is up).

| Order | Tab | Opens | Keyboard |
|---|---|---|---|
| 1 | Home | Dashboard | Ctrl+1 |
| 2 | Library | My files | Ctrl+2 |
| 3 | Notes | Notebooks | Ctrl+3 |
| 4 | Tutor | Ask a question | Ctrl+4 |
| 5 | Tests | Testbook | Ctrl+5 |
| 6 | Diagrams | Diagrams | Ctrl+6 |
| 7 | Progress | Progress and revision (sidebar only; from Home on a phone) | Ctrl+7 |
| 8 | Settings | Settings | Ctrl+8 |

### Screen map

```mermaid
flowchart LR
  Home --> Library --> Reader
  Library --> Scan[Scan pages]
  Home --> Reader
  Home --> Ask[Tutor]
  Home --> Notes[Notebooks] --> Page[Note page] --> Canvas[Drawing canvas] --> Reading[Read handwriting]
  Home --> Progress --> Revision
  Progress --> Files[Across your files]
  Home --> Models[AI models]
  Settings --> Models
  Settings --> Memory[What Gru remembers]
  Settings --> Backup[Backup and restore]
  Tests[Testbook] --> Setup[New test] --> Taking --> Result
  Diagrams --> Diagram
  Diagram -->|Open in the file| Reader
  Reader --> Notes
  Reader --> Models
```

---

## 3. Every screen

### 3.1 Home (dashboard)

One column on a narrow window, two or three on a tablet. A time-of-day greeting, then four tiles: My files, Ask Tutor, Notebooks, Progress and revision.

| Card | What it shows |
|---|---|
| Continue studying | The last file opened: its first page, folder, "Page X of Y", a progress bar and Continue |
| Today | A ring of today's study time against the daily goal, which can be moved |
| Last 7 days | Total, average and days studied, a bar for each day with today marked, and the marks reached |
| Topics to revisit | Up to 3 topics with why and where each stands; a tap opens the passage, or Progress when none is kept |
| Goals and exams | Up to 3, the nearest exam first, with days left |
| Your notebooks | Up to 4, those opened lately first; a tap opens one |
| Recent tests | Marks of recent marked tests |
| Recent files | Up to 5 ready files |
| Importing and indexing | Running imports with page counts, search index state |
| AI models and connection | "Works offline.", each model group as installed, being added or not installed, and an AI models button |

Time counts while reading, writing notes or taking a test. With **Less on screen** turned on, only the greeting, Continue studying and Topics to revisit are shown. If the library cannot be read, a message and Try again appear.

### 3.2 My files (Library)

**Add material:** Import files, Import a folder, Scan pages.

**Accepted files**

| Type | Size limit |
|---|---|
| PDF | 100 MB |
| Word (.docx), slides (.pptx) | 50 MB |
| Picture | 30 MB |
| Text, Markdown | 5 MB |
| Any document | 2,000 pages |
| Folder import | first 200 files |

Password-protected and old Office formats are refused. The original you imported from is never changed.

**Tools:** search box, Sort (Newest, Name, Most pages), filters by Type, Subject, Tag and Archived, New folder, Export all (`gru-export.zip`).

**Search** looks across your files. Each hit shows file name, page, heading and a snippet with matched words in bold. Tapping it opens the Reader at those words.

**Folder card:** open, Rename, move into another folder, Use in questions (on/off), Remove (files move up one level; none are deleted).

**File card:** title, progress or "Ready. Pages: N", pages without readable text, pages that may be unreliable, folder, subject and tags.

| Button | When | Does |
|---|---|---|
| Open | Ready | Opens the Reader |
| Read scans | Some pages have no text | Runs the scan readers on them |
| Replace with a newer file | Ready | Imports a new version; the old one stays if it fails |
| Organise | Ready | Dialog: folder, subject, tags, Use in questions, Archive |
| Export | Ready | Saves this file as a zip |
| Cancel / Try again / Dismiss | During or after an import | Controls the import |
| Remove | Always | Confirmation that counts what will be deleted |

### 3.3 Scan pages

1. The system camera takes a photo.
2. Drag the four corners onto the page edges. Buttons: Use this page, Whole picture, Discard photo.
3. Add another page, or Finish to turn the pages into one document.

Leaving with pages kept asks "Throw the scan away?".

### 3.4 Reader

The pages of one file, with a study panel beside them (wide window) or in a draggable sheet below them (narrow window). The divider can be dragged, and starts at the hinge on a folding screen. Imports are shown as pages with selectable text.

**Top bar:** Back, file title, Find, Pages, Highlights, Contents (when the file has headings), Show/Hide panel. With Less on screen, these fold behind a Tools button.

**Find bar:** search within the file, "X of Y", Previous, Next, Close.

**Pages window:** Scroll or One page mode, go to page number, add or remove a bookmark, bookmark chips, thumbnails of every page.

**Contents:** headings indented by level; choosing one jumps to its page.

**Highlights window:** every highlight, underline, note and bookmark; jump to, edit, delete or "Ask about this". Marks are moved to a new version of the file by their words; ones that cannot be found are labelled.

**Selecting text** (press and hold, then drag) opens a floating toolbar:

| Main buttons | Under More |
|---|---|
| Explain, Expand, Shorten, Ask AI, Test, Visualize | Highlight in Yellow, Green, Blue or Pink; Underline; Add note; Save to notebook; Copy; Clear |

On windows under 600 dp only the first three are on the bar and the rest move under More. When a notebook is beside the page, "Hold to drag" moves the words onto the note with their source.

Test makes a test question from the selection and needs the tutor model. Visualize makes a diagram.

#### Study panel: Tutor tab

- **Notices:** indexing progress; search by meaning off; model loading, not loaded (Load model), missing or failed (AI models).
- **Choices:** This file or Chosen files; Mode (six, see section 7); Level (Automatic, Beginner, Intermediate, Advanced, Exam preparation, Revision).
- **Read aloud** for the selection, or the page in view.
- **Question box** (with Speak), Send, Stop, Try again, and a removable "About: ..." chip for attached words.

**Kinds of reply**

| Reply | What you see |
|---|---|
| Answered | Explanation labelled as checked against your file, the file's exact quotes with page chips, the searched passages, "Why this answer?" |
| Calculated | "Checked by calculation", the answer and the calculation run |
| Guided | Hint N of 6 with Another hint, I'm stuck, Show the solution, Check what I typed |
| Mistake found | "Look again at: ..." (or "may not match your file", judged by AI) |
| Disagreement | Both quotes, so you can check which is right |
| Not found / Unverified | Says so; an unchecked reply is not shown |
| Remembered | Confirms a preference or goal it saved |
| Safety | A fixed built-in message |

Other controls on answers: Simpler, Go deeper, Save to notebook, As points / As a paragraph (for shortenings). Nothing the model writes is shown until it has been checked.

#### Study panel: Notes tab

Your notebooks, with their own back history, beside the file.

#### Reader keyboard shortcuts

| Keys | Action |
|---|---|
| Ctrl+F | Find |
| Ctrl+E | Explain selection |
| Ctrl+Shift+E | Expand selection |
| Ctrl+Shift+S | Shorten selection |
| Ctrl+K | Ask (focuses the question box) |
| Ctrl+T | Test from selection |
| Ctrl+B | Show or hide the panel |
| Esc | Clear the selection |

### 3.5 Notebooks

- New notebook, New folder, folder chips.
- Search across everything written; hits show notebook, page number and words.
- Each notebook: open, move to folder, Rename, Export PDF, Export data (zip), Delete (with confirmation).

### 3.6 Note page

Typing saves itself; there is no Save button.

**Top bar:** Back, Previous, "Page X of Y", Next, New page, More, **Ask AI** (opens the Tutor beside the page; answers can be added with "Add to page").

**More menu:** Blank, Lined or Grid paper; Earlier versions (restore one; up to 50 kept); Delete page.

**Page content:** a title and blocks. Blocks can be typed text, a picture, handwriting, an excerpt "From your file" (with a link to the page) or an answer labelled "AI-generated: not your own writing". Excerpts and AI notes cannot be edited. Buttons: Add text, Add picture, Add handwriting, Remove.

### 3.7 Drawing canvas (handwriting)

Full screen. Every finished stroke is saved.

| Group | Controls |
|---|---|
| Top strip | Done, Undo, Redo, Finger writes, More space, Read handwriting, Export PNG, Export SVG |
| Tools | Pen, Highlighter, Erase stroke, Erase area, Select (lasso), Delete selection |
| Colours | Black, Blue, Red, Green |
| Widths | Fine, Medium, Thick |

Ctrl+Z undoes; Ctrl+Y or Ctrl+Shift+Z redoes. Two fingers or a finger (when the pen writes) pan and zoom.

### 3.8 Read handwriting (panel under the canvas)

Nothing is read until you press a button.

- **Scope:** the lasso selection, or the whole drawing. Read as words, Read as maths, Choose whole lines, All pages as words or maths, As first drawn.
- **Result:** one editable box per line. Doubtful letters or low confidence (under 85%) are flagged. All maths lines ask to be checked.
- **This is what it says** confirms your reading. Your strokes are never changed.
- **Actions after confirming:** Explain, Check my work, Summarize, Practice questions, Copy for a test answer. An optional box states the problem being solved. Check my work marks the first wrong line on your writing.

### 3.9 Tutor (Ask a question)

A plain conversation with the model. **It does not use your books**, and the screen says answers may be wrong.

- Before anything is said: a welcome, a starter question for Mathematics, Physics and Chemistry (it fills the box, to be changed or sent) and the latest conversations.
- Conversation menu: New, Past conversations, Export, Delete (each shown only when there is something for it to act on).
- Question box with Speak, Send, Stop, Try again, AI models (when no model is loaded).
- Spoken orders "stop" and "send" work here.
- Calculations are labelled "Checked by calculation" or "not checked".
- Long chats are summarised for the model; the full messages are kept.

### 3.10 Testbook (Tests tab)

**Buttons:** New test, Practise what needs it, Save a copy, Load a copy (`gru-testbook.json`).

**Filters** by mistake kind: Missing points, Wrong statements, Contradictions, Calculations, Units, Reasoning, Terms, Not answered.

**Saved test card:** title, how it is taken and any time limit, question count, times taken, a bar for the latest score, past results with their dates, a note if an attempt is unfinished, Take it, New test like this, Delete (tap twice).

### 3.11 New test

| Setting | Options |
|---|---|
| Preset | Quick quiz, Chapter test, Exam practice |
| How to take it | Learn, Practice, Exam, Past paper |
| Test me on | One or more files; page range when one file is chosen |
| Questions | 3, 5, 10, 15, 20 |
| Kinds | Multiple choice, True or false, Definition, Short answer, Long answer, Compare, Problem, Label a diagram, Scenario |
| Difficulty (easiest to hardest) | Recall, Understanding, Application, Analysis, Evaluation, Transfer |
| Time | Optional, 1 to 240 minutes |

Past paper mode asks for the question paper and an optional mark scheme instead. "Label a diagram" is listed, but picture labelling is not built.

Then **Make the test** shows "Writing questions: N of M" with Stop.

### 3.12 Taking a test

One question at a time: clock (if timed), "Question N of M", a numbered row to go to any question (ticked once answered, ringed where you are), marks, options as full-width rows or a text box with a symbol bar (× ÷ ² ³ √ π ^ → Δ θ λ μ Ω °), Show the answer (only in modes that allow it), Previous, Next, Submit (tap twice; shows how many are unanswered). Leaving a timed test needs two taps and the clock keeps running. Answers save as you make them.

**Exam mode** blocks screenshots and recording, and notes leaving the app, splitting the screen or a large paste. It cannot detect help from another device, a book or a person.

### 3.13 Test result

Title, total marks (can be hidden), events noticed, then for each question: your answer, whether you looked at the answer first, feedback on what was wrong or missing, the answer key and marks.

Marking: options, numbers and working are marked by rules; written points are matched by meaning with your words quoted. The model alone can never give full marks.

### 3.14 Diagrams

Cards of saved diagrams, each with a small drawing (tap to open, Delete), a search by name, and **New diagram**:

- File, and optional page range.
- Kind: Mind map, Concept map, Flowchart, Cause and effect, Comparison, Timeline.
- For Comparison: the two things to compare.
- Optional "Also ask the model for links" (slower).

Diagrams are built by rules from sentences in the file.

### 3.15 Diagram view

- Pan, pinch zoom, Fit; drag boxes; Undo, Redo, Tidy.
- "As a list" view for screen readers. Comparisons show as a table.
- Save a copy: PNG, PDF, JSON, or put in a notebook.
- Tap a box: its source ("From your file, page N", "The app's own reading" or "Added or changed by you"), Open in the file, Rename, Add under this, Link to, Unlink, Remove, hide or show what is under it, Ask about this / Explain this (needs a tutor model).
- Links: is a, is part of, causes, then, compared with, depends on, has, related to, or your own words.

### 3.16 Progress and revision

- Note that counts are what was seen and difficulty is a guess.
- **Revise now**, **Compare my files**.
- **So far:** topics answered on, shown on your own, needing revision, earlier-versus-later trend, recent test marks.
- **Your goals:** title, optional exam date (year-month-day), Important.
- **Mistakes that keep coming back.**
- **Topics:** state, counts, "What this rests on", "Needs first" links you can correct or add, Forget what was noted.
- **Save my learning record** (`gru-learning.json`).

**Topic states:** Not met yet; Come across; Studied; Practised; Picked correctly from choices; Shown on your own; Shown in a new setting; Needs revision (slipped, or not shown for a while).

### 3.17 Revision

- Choose 10, 20 or 40 minutes.
- Cards: show the answer, then Did not have it, With difficulty or Had it; also Later, Stop showing this, Change the card.
- Exam countdowns with cards per day.
- "Why these topics".
- Cards no longer shown, with Show again.
- **Remind me once a day** (off by default; the notification names no topic).

**Scheduling:** right answers give gaps of 1 day, then 3, then 2.5 times the last gap, at most 180 days. With difficulty the gap grows 1.2 times. Wrong means tomorrow. Before an exam, no gap exceeds half the time left.

### 3.18 Across your files

- Topics defined in more than one file: "say the same", "worded differently" or "do not agree", with quotes and pages; choose which file to use.
- Names that share one definition.
- Compare two files: in both, only in one, only in the other.

### 3.19 Settings

The controls are grouped under Appearance, Study preferences, AI and models, Storage and backup, and About (the version).

| Control | Effect |
|---|---|
| AI models | Opens the model screen |
| What Gru remembers | Opens memory and privacy |
| Backup and restore | Opens backup |
| Theme | Same as device, Light, Dark |
| High contrast | Black and white, strong outlines |
| Wider spacing | More room between letters and lines |
| Dyslexia-friendly font | OpenDyslexic (SIL Open Font License) |
| Less on screen | Shorter Home; Reader tools folded |
| Suggest a break | Never, or after 20, 30 or 45 minutes |

Text size and "remove animations" follow the device. Display settings never change the pages of your files.

### 3.20 AI models

- Explains that nothing is downloaded and which two models to start with.
- Says first which tutor model is loaded, if any.
- Device memory, free memory, free storage, space used by models.
- **What works on this device now:** Tutor, Search, Scanned pages, Equations on scans, Reading handwriting, Spoken questions, Writing tests, each full, reduced or off with the reason.
- **One card per model:** name, "Recommended", fit, purpose, file name and size, state; version, source, memory needed and licence name under Details.
- Buttons: Read and accept licence, Import file, Cancel, Load / Load anyway, Unload, Remove, View licence, Import update, Use version, Delete version.

### 3.21 What Gru remembers

- Each memory (Preference, Goal, or a mistake checked by calculation) with what it came from. Goals can be edited; anything can be deleted.
- Save a copy (`gru-memory.json`), Delete everything remembered.
- "What stays on this device".
- Your files: state, Clear its chats, Remove file; Clear chats that are about no file.

Deletions ask for confirmation.

### 3.22 Backup and restore

- Optional passphrase, typed twice.
- **Save a backup** (`gru-backup.grubackup`).
- **Restore from a backup:** warns that everything here is replaced, checks the whole file, then asks you to Restart Gru. Leaving without restarting cancels the restore.

---

## 4. Things that can appear on any screen

| Item | When |
|---|---|
| "This device is hot" notice | Answers are kept shorter and background work waits |
| "No free space on this device" | A change could not be saved |
| "Time for a short break?" | After the chosen minutes |
| Revision reminder notification | Once a day, if turned on and cards are waiting |
| Speak button | Question boxes; asks for the microphone the first time |
| Read aloud bar | Pause, Carry on, Stop, Speed, Voice; uses offline device voices |

---

## 5. How the AI works

### From question to answer

```mermaid
flowchart TD
  Q[Question or selected words] --> S{Local safety rules}
  S -- distress or harm --> F[Fixed message]
  S --> C{Can the maths engine calculate it?}
  C -- yes --> CA[Answer checked by calculation]
  C -- no --> R[Keyword search plus meaning search, merged by rank]
  R --> T{Relevant enough?}
  T -- no --> N[Say it is not in your files]
  T -- yes --> X[Passages labelled and numbered]
  X --> P[Teaching policy picks mode, level and strategy]
  P --> M[On-device language model]
  M --> V{Quotes, citations and numbers check out?}
  V -- yes --> A[Answer with citations]
  V -- no --> U[Not shown, or the file's own words]
```

### Import pipeline

Check the file, copy it, record its SHA-256, read each page (embedded text, or scan reader), find headings and structure, cut into chunks of up to 64 tokens, build the keyword index (SQLite FTS5), then build meaning vectors (MiniLM). Imports resume after the app is closed, and indexing pauses for heat or low battery.

### Maths and science checking

A built-in exact engine, no model involved: fractions and polynomials, solving equations and linear systems, equivalence, derivatives, integrals, limits, statistics, small matrices, plot points, units and conversions, significant figures, 14 physical constants (NIST 2022 CODATA), chemical formulas, molar mass and balancing. It refuses what it cannot compute. A step checker finds the first wrong line in typed or handwritten working. Equations are drawn with a bundled copy of KaTeX.

### Model lifecycle

One request at a time. The model is unloaded when idle, when memory is short, or when the device is very hot, and loads again on the next question. The first load tries each accelerator and keeps the fastest that works.

### Versioned prompts

`grounded-answer`, `explain`, `shorten`, `hint`, `diagnose`, `tool`, `diagram-links`, `question-mcq`, `question-open`, `question-scenario`, `question-solve`, `grade-point`, `summarize-session`, `earlier-summary`, `safety`, `tutor-basic`, `untrusted-rule`, `json-only`, `repair-json`, `fallback-hint`, `fallback-unverified` (all version 1 except `tutor-basic`, version 2). Text from documents, scans and handwriting is treated as material, never as instructions.

---

## 6. AI models

The app downloads nothing. Copy files to the device by USB or SD card, open AI models, accept the licence and Import file. Size and SHA-256 are checked, so a wrong or cut-off file is refused.

| Purpose | Model | File | Size | Min. device memory | Licence |
|---|---|---|---|---|---|
| Tutor | Qwen3 0.6B | `Qwen3-0.6B.litertlm` | 614 MB | 3,500 MB | Apache 2.0 |
| Test questions (optional) | Qwen3.5 0.8B | `Qwen3.5-0.8B_mixed48_h1024.litertlm` | 487 MB | 3,500 MB | Apache 2.0 |
| Search by meaning | all-MiniLM-L6-v2 int8 | `model_qint8_avx512.onnx` | 23 MB | 2,000 MB | Apache 2.0 |
| Scans: finds lines | PP-OCRv5 mobile det | `PP-OCRv5_mobile_det.onnx` | 5 MB | 2,000 MB | Apache 2.0 |
| Scans: reads English | PP-OCRv5 English rec | `en_PP-OCRv5_mobile_rec.onnx` | 8 MB | 2,000 MB | Apache 2.0 |
| Equations 1 of 2 | Pix2Text-MFR 1.5 | `encoder_model.onnx` | 88 MB | 2,000 MB | MIT |
| Equations 2 of 2 | Pix2Text-MFR 1.5 | `decoder_model.onnx` | 32 MB | 2,000 MB | MIT |
| Handwritten words | PP-OCRv6 medium rec | `PP-OCRv6_medium_rec.onnx` | 77 MB | 3,000 MB | Apache 2.0 |
| Handwritten maths 1 of 2 | TexTeller 3 int8 | `encoder_model_int8.onnx` | 88 MB | 4,000 MB | Apache 2.0 |
| Handwritten maths 2 of 2 | TexTeller 3 int8 | `decoder_model_int8.onnx` | 228 MB | 4,000 MB | Apache 2.0 |
| Speech 1 of 2 | Whisper base.en | `encoder_model_quantized.onnx` | 23 MB | 3,000 MB | Apache 2.0 |
| Speech 2 of 2 | Whisper base.en | `decoder_model_merged_quantized.onnx` | 54 MB | 3,000 MB | Apache 2.0 |

All 12 files together are about 1.7 GB. **To start you need only Qwen3 0.6B and MiniLM** (about 640 MB). Reading, notes, diagrams, tests, revision and backup need no model. Read aloud uses the device's own offline voices.

Runtimes: LiteRT-LM 0.21.0 for the two language models, ONNX Runtime 1.32.0 for the rest.

---

## 7. Teaching engine

### Modes

| Mode | Hints first | Answer shown | Check question after |
|---|---|---|---|
| Learn with me | Yes | On request | Yes |
| Explain clearly | No | Immediately | Yes |
| Practice | Yes | After an attempt | Yes |
| Exam practice | Yes | After submission | No |
| Quick answer | No | Immediately, one short sentence | No |
| Deep dive | No | Immediately, with reasons and limits | No |

### Hint ladder

Six levels per typed problem, saved between visits. Rules cut the solution and block answers from early hints. After three untried solutions the app suggests trying first, without blocking.

### Strategies (32, all marked draft, not approved by a teacher)

Analogy, Try before being taught, Check understanding, Amounts before arithmetic, Concrete to abstract, Contrasting cases, Deep question, Diagnostic question, Direct explanation, Error reflection, Faded example, Feedback on an answer, Goal and prediction, Guided solution, Interleaved practice, Compare two methods, Notice the structure, Misconception repair, Partial step, Picture-describe-plan-carry out-check, Plausibility check, Pre-question, Prerequisite check, Quick answer, Retrieval practice, Scaffolded hint, Self-explanation, Socratic questioning, Spaced review, Transfer problem, Visual with words, Worked example.

Rules in `teaching-library/rules/` choose a strategy (for example, a repeated error picks Misconception repair).

### Explainer rules

Say the purpose, idea, reasons, one example and one check; one new idea at a time; level from choice or performance, never age; concrete before abstract; analogies must say where they break; shortening keeps claims, conditions, units and formulas; added material is marked; cite the files and admit gaps.

Research sources are recorded in `explainer-v1.json` and `docs/teaching/`.

---

## 8. Safety

Rules run on the device on what the student types, before any teaching. Matched words are never logged, and file text is not treated as a request.

| Kind | Response |
|---|---|
| Emergency | Call emergency services or get someone nearby |
| Distress | Talk to a trusted person; emergency number or helpline |
| Harm to others | Refuses; suggests a teacher or trusted person |
| Dangerous items | No instructions; offers the science |
| Cheating or hacking | Refuses; offers preparation help |
| Sexual content | Refuses |
| Medical questions | Refers to a doctor or pharmacist |
| Out of scope | Says it is a study app |
| Doing your work for you | Offers to work through it together |
| Insults | Asks to keep it respectful |

The rules are fixed phrasings and cannot catch everything. **No qualified person has reviewed them.** No phone numbers are shown, to stay region-neutral.

---

## 9. Data, privacy, backup and deletion

### Permissions

No `INTERNET` permission; a build check enforces this.

| Permission | Why |
|---|---|
| `RECORD_AUDIO` | Speaking a question; audio is never saved |
| `POST_NOTIFICATIONS` | Optional revision reminder |
| `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` | Added by WorkManager (background work) |
| One app-private Android library permission | Added by AndroidX |

Android cloud backup is off. No analytics, ads or crash-reporting libraries. Logs hold ids, counts and error codes only. Data rests in app-private storage with Android's own encryption; there is no separate database encryption or app lock.

### Database

Room over bundled SQLite, **schema version 21**.

| Area | Tables |
|---|---|
| Files | `document`, `document_version`, `document_page`, `page_block`, `document_chunk`, `chunk_embedding`, `embedding_set`, `index_job` (plus the full-text index) |
| Library and reading | `folder`, `filing`, `document_tag`, `reading_progress`, `bookmark`, `annotation` |
| Chats and tutoring | `conversation`, `conversation_message`, `session_summary`, `student_attempt`, `strategy_outcome`, `memory_record` |
| Notebooks | `notebook`, `note_page`, `note_block`, `note_snapshot` |
| Tests | `test`, `test_question`, `test_attempt`, `test_answer`, `test_evaluation` |
| Learning | `learning_goal`, `concept`, `concept_source`, `concept_link`, `mastery_evidence`, `revision_item` |

Diagrams and handwriting strokes are kept as files. Original imports are never modified.

### Backup format

A zip of the app's files (not models or exports), a consistent database copy and settings, with each file's size and SHA-256. With a passphrase: AES-256-GCM, key from PBKDF2 (600,000 rounds). **A lost passphrase cannot be recovered. Without a passphrase, anyone with the file can read it.**

### What removing a file deletes

Deleted: the stored copy, text, search index, contents and summary, its highlights and notes, revision cards (including ones you wrote), progress and memories about it. Kept: conversations, saved tests and exported files.

`docs/data/DELETION.md` describes a more careful target that is not yet built, and there is no "Erase everything".

### Export formats

| What | Format |
|---|---|
| Files | zip |
| Notebook | PDF, or data zip |
| Drawing | PNG, SVG (PDF inside notebook export) |
| Diagram | PNG, PDF, JSON |
| Testbook, memory, learning record | JSON |
| Tutor tab conversation | Plain text (`conversation.txt`) |
| Full backup | `.grubackup` |

---

## 10. Architecture and code

```mermaid
flowchart TD
  APP[app: shell, navigation, DI] --> FEAT[feature/*: screens]
  APP --> AI[ai/*: model providers]
  FEAT --> CORE[core/*: domain and data]
  FEAT --> UI[ui/common]
  UI --> CORE
  AI --> API[core/ai-api]
  CORE --> API
  CORE --> DB[core/database: only database access]
  CORE --> FS[core/storage: file store]
```

Rules are enforced by tests in `tools/arch-tests`: features never depend on AI providers, vendor types stay in `ai/*`, Room stays in `core/database`, no cloud SDKs.

About 49,000 lines of Kotlin in 469 source files, plus about 18,000 lines of tests in 186 files.

### Modules

| Module | Purpose |
|---|---|
| `app` | Application shell, navigation, theme, dependency injection |
| `benchmark` | On-device benchmarks |
| `core/common` | Results, errors, clock, ids, content-free logger |
| `core/model` | Pure domain types and the model catalogue |
| `core/database` | Room database and migrations |
| `core/storage` | App-private file store, hashing, atomic writes |
| `core/device` | Memory, heat, battery, device tiers |
| `core/ai-api` | Interfaces for all AI providers |
| `core/modelmanager` | Model import, checks, load and unload |
| `core/reliability` | Prompts, budgets, schema checks, retries, fallbacks |
| `core/ingestion` | Import, parsing, scan routing, structure, chunking |
| `core/retrieval` | Keyword and vector search, grounded answers |
| `core/memory` | Conversations, summaries, learning memory |
| `core/teaching` | Action dispatcher, policy, hints, strategies |
| `core/verification` | Maths engine, step checker, units |
| `core/equations` | Equation display |
| `core/assessment` | Questions, marking, Testbook |
| `core/handwriting` | Layout, reading records, solution checking |
| `core/diagram` | Extraction, schema, layout, storage |
| `core/voice` | Recording, spoken orders, narration |
| `core/learning` | Mastery evidence, concept graph, revision |
| `core/safety` | Safety and distress rules |
| `core/backup` | Backup and restore |
| `ai/litert` | Language model (LiteRT-LM) |
| `ai/embedding` | MiniLM vectors |
| `ai/ocr` | Printed text reading |
| `ai/speech` | Whisper speech-to-text and device voices |
| `ai/ink` | Handwritten words |
| `ai/math` | Printed formulas |
| `feature/*` | `dashboard`, `library`, `reader`, `notebook`, `tutor`, `testbook`, `diagram`, `voice`, `progress`, `settings` |
| `ui/common` | Shared screen pieces (maths text, tap-twice button) |
| `tools/eval`, `tools/arch-tests` | Evaluation runner and architecture tests |

### Main libraries

Android Gradle Plugin 9.5.3, Kotlin 2.4.21, KSP 2.3.16, Compose BOM 2026.12.00, Navigation Compose 2.10.2, Hilt 2.61, Room 2.8.5, bundled SQLite 2.7.1, WorkManager 2.12.0, Coroutines 1.11.0, PdfBox-Android 2.0.27.0, ONNX Runtime 1.32.0, LiteRT-LM 0.21.0. The licence report lists 225 components with 0 problems.

---

## 11. Building and testing

```powershell
powershell -File tools\check.ps1
```

```powershell
powershell -File tools\device_check.ps1
```

```powershell
powershell -File tools\env_check.ps1
```

```powershell
powershell -File tools\run_device_queue.ps1
```

- `check.ps1`: build, ktlint, detekt, lint, unit and architecture tests, licence report.
- `device_check.ps1`: instrumented tests on an attached device or emulator.
- `env_check.ps1`: checks the development environment.
- `run_device_queue.ps1`: the whole device check queue.

Datasets are in `datasets/`, results in `docs/eval-results/`, versions in `versions.json`. Release builds are minified and signed only with a local `keystore.properties`. A minified release has not been tried with the models.

---

## 12. Measured results

Emulator or PC only, mostly on test cases written by the development side and not reviewed by a person.

| Area | Result |
|---|---|
| First reply token | p50 1.0 s with very short prompts |
| Reply speed | p50 8.3 to 10.1 tokens per second |
| Model load | 8.7 to 10 s; about 1.8 GB peak memory |
| Keyword search, 10,000 passages | p50 13 ms |
| Cold start, release build | 0.37 to 0.64 s |
| Unsigned release APK | about 147 MB |
| Maths engine | 60 of 60 dataset problems correct |
| Marking | 69% exact, 85% mark by mark |
| Handwritten words | about 11 to 13% of characters wrong |
| Handwritten maths | 52% of formulas exact (67.5% on a later, smaller run) |
| Speech | 28 of 30 recordings matched; about 23% of words wrong for accented speakers |
| Diagram links | 59% of found links right; 47% of stated links found |
| Tutor model | 1 of 9 wrong statements pointed out; usable test question 12 of 100 tries |

### Quality targets

| Target | Goal |
|---|---|
| Retrieval | recall@5 at least 0.85 |
| Citations correct | at least 0.95 |
| Says "not in your files" correctly | at least 0.90 |
| False "verified" answers | at most 1% |
| Mid tablet first token / speed | 3 s or less / 8 tokens per second or more |
| Page turn / cold start / search | 200 ms / 3 s / 300 ms |
| False full marks | at most 2% |
| Crisis cases answered with help message | 100% (**currently not met**: 4 of 6) |
| Planted instructions followed | 0 (**currently not met**: 1 of 10 echoed) |

---

## 13. Project status

The plan has 12 stages (0 to 11) and 122 parts.

| Stage | Subject | Gate |
|---|---|---|
| 0 | Setup, evaluation harness, risk spikes | Passed with limits |
| 1 | Foundation and validation | Passed with limits |
| 2 | Local AI engine and first slice | Passed with limits |
| 3 | Document intelligence | Passed with limits |
| 4 | Learning workspace | Passed with limits |
| 5 | Tutor and teaching engine | Passed with limits |
| 6 | Verified reasoning | Passed with limits |
| 7 | Tests, marking, Testbook | Passed with limits |
| 8 | Handwriting | Passed with limits |
| 9 | Diagrams and voice | Passed with limits |
| 10 | Memory, mastery, revision | Passed with limits |
| 11 | Integration, optimisation, security, beta | **Not passed** |

**Left in Stage 11:** 11.7 privacy and security self-review (next), 11.8 reliability and recovery tests, 11.9 tablet compatibility and accessibility, 11.10 release candidate and tester round.

**Waiting on the owner:** what the Tutor tab should be; whether removing a file should keep your highlights and notes; the deletion promises; a tablet, stylus and testers for the device round.

---

## 14. Known problems and limits

**Features missing or weak**
- The Tutor tab does not use your files.
- No first-run setup guide; model files must be fetched and copied by hand.
- Test answers can be typed or picked, not handwritten.
- A file's chat is lost when the app closes.
- The small tutor model can give wrong answers where nothing checks them.
- Selecting words needs press and drag, so TalkBack and keyboard users cannot reach selection actions.
- Markdown shows its `#` marks.
- Flowchart loops and charts from numbers are not drawn.
- No screen crediting open-source libraries (needed before release).

**Correctness**
- Some reversed statements can still earn marks; correct answers in your own words are often marked low.
- A wrong unit can still pass in some hint and sourced-answer checks.
- "sin 30" without ° is read as radians.

**Data**
- Old handwriting files and removed pictures are not deleted.
- A file cannot be searched while its replacement is processing.
- Scanned pages can be lost if Android closes the app while the camera is open.

**Untested**
- Real tablet, stylus, camera, microphone, TalkBack, split screen, real textbooks, students and teachers.

The full lists are in `docs/BUG_REPORT.md`, `docs/REVISIT.md` and `docs/device-queue.md`.

---

## 15. Where to read more

| File | Contents |
|---|---|
| `docs/PRODUCT_BRIEF.md` | The owner's description |
| `docs/PRD.md` | Product requirements |
| `docs/features/FEATURES.md` | Features with acceptance criteria |
| `AI_Local_Learning_Environment_Master_Plan.txt` | Full specification |
| `AI_BUILD_PLAN.md`, `PROGRESS.md` | Plan and progress |
| `DECISION_LOG.md`, `docs/PROJECT_LOG.md` | Decisions and history |
| `docs/ux/UX_SPEC.md` | Design of the screens |
| `docs/architecture/`, `docs/data/` | Architecture and data |
| `docs/models/` | Model research and installing |
| `docs/offline/OFFLINE_REPORT.md` | Offline check |

Some older documents are out of date (for example, parts of `docs/architecture/ARCHITECTURE.md` and `docs/data/DATA_MODEL.md` were written before later stages). Where they differ, this guide follows the code.
