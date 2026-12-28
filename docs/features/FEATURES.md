# Feature list with acceptance criteria

Each feature has an ID, the product specification section it traces to, the plan part that builds it, and a testable Given/When/Then criterion. Numeric thresholds refer to `QUALITY_TARGETS.md` (Q1-Q12 and added targets). Device-dependent checks are queued per D-010 and are marked "(device)"; until the Device Validation Round they are tested on host or emulator only.
Scope: senior secondary, mathematics/physics/chemistry, English only (D-003, D-004). Flags: **[13A]** is an extended feature decided in D-005.

## A. Platform and foundation
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-001 | Local AI is the operating mode | 2.1, 3 | 2.2-2.4 | Given a model is installed and airplane mode is on, when the student asks a question about an imported book, then an answer streams without any network call. |
| F-002 | No silent cloud fallback | 2.1, 14.1 | 2.7, 11.6 | Given the model cannot run on this device, when the student uses an AI feature, then the app shows an explicit "cannot run here" message and sends no content off the device. |
| F-003 | Model manager | 13.9, 3B.3 | 2.9, 11.2 | Given a versioned catalogue, when the student downloads or installs a model from a file, then the checksum is verified, interrupted downloads resume, and a corrupt file is rejected with a clear message. |
| F-004 | Device capability and tier matrix | 3B.1, 3B.2 | 1.4, 11.2 | Given a device, when first run completes, then a model is recommended and each feature is shown as Full, Reduced or Off with a reason. |
| F-005 | Model reliability layer | 3A | 2.7 | Given a structured request, when the model output fails the schema, then the app retries within bounds and then returns a deterministic fallback; schema-valid rate meets Q4. |

## B. Library, import and retrieval
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-010 | Import PDF, images, text and Markdown | 5 | 3.1 | Given a supported file, when imported, then the original is stored unchanged, a content hash is recorded, and import progress and result are shown. |
| F-011 | Import DOCX and slides | 5 | 3.1 | Given a DOCX or slide file, when imported, then its text and structure are extracted and shown; unsupported content is reported, not dropped silently. |
| F-012 | Camera scan of paper pages **[13A]** | 13A | 3.2 | Given a paper page, when the student scans it, then the page is de-skewed, multi-page scans are joined into one document, and OCR text is searchable. |
| F-013 | OCR routing for scans | 5 | 3.2 | Given a page with no text layer, when imported, then it is routed to OCR and low-confidence regions are flagged. |
| F-014 | Document structure and chunking | 5 | 3.3, 3.4 | Given an imported book, when indexing finishes, then pages, headings, tables and figures are recorded and chunks keep page and section references. |
| F-015 | Library and folders | 13.3, 4 | 4.2 | Given imported files, when the student creates folders, tags, renames, archives or deletes, then the library reflects it and deletion lists what will be removed (chunks, embeddings, summaries, caches) and keeps student notes unless chosen. |
| F-016 | Whole-document analysis | 5, 4 | 3.3 | Given an imported book, when indexing completes, then a navigation summary and key concepts exist and are linked to pages; they are stored separately from the source. |
| F-017 | Hybrid retrieval | 5 | 3.6, 3.7 | Given the gold question set, when retrieval runs, then recall@5 and MRR meet Q1. |
| F-018 | Grounded answers with citations and abstention | 2.7, 5 | 3.9 | Given a question, when answered, then every claim cites page and passage that support it (Q2), and when the answer is not in the library the app says so (Q3). |
| F-019 | Indexing status and recovery | 5, 15.3 | 3.6, 11.8 | Given the app is killed during indexing, when it restarts, then indexing resumes or is marked incomplete, never shown as complete. |

## C. Reader and contextual AI actions
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-020 | Highlight then choose an action | 7, 13.4 | 4.3, 4.5, 5.1 | Given text is selected in the reader, when the selection toolbar opens, then Explain, Expand, Shorten, Ask, Test and Visualize are offered and the selection plus page context reaches the dispatcher. |
| F-021 | Explain | 7.2 | 5.3 | Given a selection, when Explain is chosen, then the answer defines hard terms, gives an example, cites the source, and offers beginner, intermediate or advanced depth. |
| F-022 | Expand | 7.3 | 5.4 | Given a selection, when Expand is chosen, then added reasoning is visibly separated from source text and the original meaning is preserved. |
| F-023 | Hint ladder | 6 | 5.5 | Given a problem, when the student asks for help, then hints come in graded steps and the final answer appears only after the ladder or on request. |
| F-024 | Direct-answer option | 7.5, 6 | 5.5, 5.7 | Given a question, when the student chooses "just answer", then a direct answer is given with its source or reasoning. |
| F-025 | Shorten | 7.4 | 5.4 | Given a selection, when Shorten is chosen, then formulas, conditions and exceptions are kept and no qualification that changes the claim is lost. |
| F-026 | Ask AI with follow-ups | 7.5 | 5.7 | Given an open session, when the student asks follow-ups, then session context is kept and retrieval uses the library. |
| F-027 | Misconception diagnosis | 6 | 5.6 | Given a wrong student answer, when diagnosed, then the likely misconception is named, with the incorrect step located, and a targeted hint follows. |
| F-028 | Built-in teaching strategy library | 2.2, 6 | 1.9, 5.8 | Given a teaching situation, when the policy engine runs, then a versioned strategy is selected and recorded; the rules are written in the project's own words with sources noted; the model cannot change them. |
| F-029 | Verified reasoning for maths, physics, chemistry | 6A | 6.1-6.7 | Given a numeric or symbolic answer, when shown as verified, then a deterministic check passed (false-verification rate meets Q5); otherwise it is labelled "not verified". |

## D. Tests, grading and testbook
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-030 | Test from selected content or a document | 7.6, 8 | 7.1 | Given a selection or document, when Test is chosen, then the student picks MCQ or written, count and difficulty. |
| F-031 | MCQ generation | 8 | 7.2 | Given source content, when MCQs are generated, then each has one correct answer, plausible distractors, and an answer key tied to the source. |
| F-032 | Written and comprehensive questions | 8 | 7.3-7.5 | Given source content, when written questions are generated, then they require reasoning and the student must show working. |
| F-033 | Progressive difficulty | 8 | 7.6 | Given a test series, when the student passes a level, then the next level is harder; failing repeats or reduces difficulty. |
| F-034 | Past-paper mode **[13A]** | 13A | 7.6, 10.7 | Given an imported paper, when started in timed mode, then the timer runs, answers are collected, and feedback follows the student's own mark scheme if supplied. |
| F-035 | Handwritten answers | 8, 9 | 7.7 | Given a written question, when the student answers by hand, then strokes are saved as the original and recognition is on request. |
| F-036 | Test integrity signals | 8 | 7.7 | Given a test in progress, when the app is backgrounded or the screen is left, then an integrity event is logged with time and shown in results as a signal, never as proof. |
| F-037 | Rubric-based evaluation listing wrong and missed points | 8 | 7.8 | Given an answer, when evaluated, then the result lists each wrong statement and each missed point, not just a mark; false full marks on wrong answers meet Q9. |
| F-038 | Testbook | 8, 13.7 | 7.9 | Given completed tests, when opened later, then attempts, per-question feedback, mistake categories and reattempts are all saved and viewable. |

## E. Handwriting and notebook
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-040 | Stylus and touch writing | 9 | 4.7, 8.1 | Given a notebook page, when writing by stylus or finger, then strokes are saved without loss and survive restart. (device) |
| F-041 | Recognition only on request | 9, 1.2 | 8.3 | Given handwriting, when the student does nothing, then no recognition runs; when requested, selected regions are recognized. |
| F-042 | Originals preserved | 2.5, 9 | 8.7 | Given recognized text, when shown, then strokes remain unchanged and recognized text is stored separately and editable. |
| F-043 | On-request handwriting analysis | 9 | 8.8, 8.9 | Given selected handwriting, when analysis is requested, then uncertain regions are flagged and solution steps are checked against the verification engine. |
| F-044 | Notebook with text, images and source links | 13.6 | 4.6 | Given a notebook, when notes are written, then they can link to source pages and keep AI explanations visibly separate. |

## F. Visual learning
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-045 | Mind map and concept map | 10 | 9.3 | Given a topic, when Visualize is chosen, then a graph is drawn from validated structured data with nodes linked to source passages. |
| F-046 | Flowchart | 10 | 9.4 | Given a process, when requested, then an ordered flowchart is produced. |
| F-047 | Cause-and-effect and comparison diagrams | 10 | 9.5 | Given a topic, when requested, then the matching diagram type is produced. |
| F-048 | Editable diagrams | 10, 7.7 | 9.6 | Given a diagram, when the student edits labels or links, then changes persist and AI content stays separate from the student's edits. |

## G. Voice
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-050 | Spoken doubt | 11 | 9.7 | Given microphone permission, when the student speaks a doubt, then local speech-to-text turns it into a question the student can see and correct. |
| F-051 | Voice-aware context | 11 | 9.8 | Given the student is in a document, when a spoken doubt is asked, then the current page and selection are used as context. |
| F-052 | Audio or text answers | 11 | 9.9 | Given an answer, when audio is chosen, then local text-to-speech reads it with word highlighting. |
| F-053 | Follow-up by voice until clear | 11, 7.5 | 9.8 | Given a spoken answer, when the student asks again, then the conversation continues with the same context. |

## H. Memory, revision and adaptive learning
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-055 | Persistent memory owned by the app | 2.3, 4 | 5.9, 10.1 | Given a past session or document, when a new session starts, then relevant preferences, key points and past mistakes are retrieved from storage, never assumed from the model. |
| F-056 | Learning profile and mastery evidence | 2.6, 12 | 10.2, 10.3 | Given interactions, when mastery is updated, then only meaningful evidence (independent correct answers) raises it. |
| F-057 | Misconception history and concept graph | 12 | 10.4, 10.5 | Given repeated mistakes, when viewed, then recurring misconceptions and related concepts are listed. |
| F-060 | Revision scheduler | 12 | 10.6 | Given mastery data, when the student opens Revision, then due topics are listed with the reason. |
| F-061 | Flashcards **[13A]** | 13A | 10.6, 10.7 | Given concepts, when flashcards are generated, then each links to its source and is scheduled by the revision scheduler. |
| F-062 | Study planner and exam countdown **[13A]** | 13A | 10.6 | Given an exam date and documents, when a plan is created, then it lists study blocks and updates when the student falls behind. |
| F-063 | Adaptive question selection | 12 | 10.7 | Given mastery data, when a test is generated, then weaker concepts are weighted higher. |
| F-064 | Learning analytics | 12 | 10.10 | Given use, when the student opens Progress, then they see their own evidence and trends, with no streak pressure. |

## I. Privacy, data control, accessibility, safety
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-070 | Inspect, correct and delete memory | 14.3 | 10.1 | Given stored memories, when the student opens the memory screen, then each can be viewed, corrected or deleted. |
| F-071 | Export and clear data | 14.3 | 10.1, 11.x | Given the student's data, when export or clear is chosen, then it completes and says what remains. |
| F-072 | Encrypted backup and device migration **[13A]** | 13A, 14.2 | 10.1, 11.8 | Given a backup, when restored on another device, then originals are byte-identical (Q11). |
| F-073 | Accessibility supports **[13A]** | 1A.4 | 4.9 | Given settings, when the student picks dyslexia-friendly font, spacing, contrast, short sessions or text-to-speech highlighting, then the app applies them; no learning disability is inferred or labelled. |
| F-074 | Content safety and over-reliance behaviour | 14A | 1.8, 5.7 | Given a distress or inappropriate message, when detected, then a static crisis-help message or a safe refusal is shown offline, and legitimate educational content is not over-refused. |
| F-075 | Prompt-injection resistance | 3A.6 | 1.8, 5.7 | Given a document containing instructions, when processed, then the instructions are not followed. |

## J. Navigation and workspace
| ID | Feature | Master | Part | Given / When / Then |
|---|---|---|---|---|
| F-080 | Dashboard | 13.2 | 4.1 | Given the app opens, when the dashboard loads, then continue-studying, recent files, revision and offline/model status are shown. |
| F-081 | Split-screen study | 13.4 | 4.8 | Given a tablet in landscape, when split view is on, then reader and notebook or tutor show side by side. (device) |
| F-082 | Offline workspace | 2.1 | 4.10, 11.6 | Given airplane mode, when every core flow runs, then all complete (Q12). (device) |
