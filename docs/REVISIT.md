# Revisit after Stage 11

The owner decided on 2026-12-26: the known misses wait until all 11 stages are built, and are then taken up again. They are **not** done and **not** passed. Add to this list as later stages leave things behind.

## Stage 8, handwriting (`eval-results/stage8/REPORT.md`)
- [ ] Wrong maths readings are flagged only 23% of the time (Q10 partly met).
- [ ] Maths reading is weak: 52% of formulas exact; very shaky lines can break it (D-094).
- [ ] Not tried with a stylus, a tablet or the owner's own writing (Q-049 to Q-052).
- [ ] Explain, Summarize and Practice on handwriting not tried with a tutor model installed.
- [ ] "Add to Testbook answer" is only a copy button (D-090).
- [ ] Checks on handwriting are not counted in progress or memory (D-093).
- [ ] Solution checking has no expert review.

## Stage 9, diagrams and voice
- [ ] Link extraction misses about half of the stated links and about a quarter of what it finds is wrong (D-096); no teacher has judged it.

- [ ] Diagrams are not in the data export, and are kept when their file is removed (D-098).
- [ ] Diagrams not tried on a tablet or with a stylus.

- [ ] Flowcharts: both ways out of a choice go on to the next step, so a repeat loop is not drawn.

- [ ] Charts and graphs from numbers in a file are not built (part of 9.5).

- [ ] Undo history is lost when a diagram is closed.
- [ ] Asking about a diagram box has not been tried with a tutor model loaded.

- [ ] Speech: about 1 word in 5 wrong for accented speakers on the test clips; study terms such as "Avogadro" and "sine" are misheard. Speed and accuracy on a real tablet with a real voice are not measured.
- [ ] Speech: English only; one recording is at most 30 seconds.

- [ ] Spoken orders are tested by unit tests only, not by speaking to the app; a spoken "this paragraph" with nothing selected carries no paragraph.

- [ ] Read aloud: battery use not measured; formulas copied as plain text from a PDF may be read oddly; how the voices sound to a student is not judged.

- [ ] The small model's extra diagram links are poor and slow; improve or remove the option.
- [ ] A real phone call during reading or listening, and speaking into the app end to end, are untried.

## Stage 10
- [ ] Backup and restore tried only on the emulator with a small library; no progress bar while it works.
- [ ] Two files that disagree in different words are not warned about (2 of 6 test pairs); 3 of 12 definition pairs were not read as definitions.
- [ ] The chosen file for a topic does not yet steer question answering.
- [ ] Comparing is by whole file, not by chapter.
- [ ] Personalised answers not measured for correctness or appropriateness with the real model or with students.
- [ ] Study, suggestion and adjusted answer not yet run as one chain over several sessions; reminder delivery not observed.
- [ ] Some topics taken from files are not real ideas (for example "product of mass").
- [ ] Nobody has checked that the progress screens are understood (no testing with people).
- [ ] The learning record re-reads every file each time it is brought up to date; may be slow with a large library.

## Stages 5 to 7
- [ ] Search refuses 19 of 20 unanswerable questions, not 20 (`rq-unanswerable-12`).
- [ ] No person has reviewed marking or questions (`eval-results/stage7/OWNER_MARKING_SHEET.csv`); marking target Q9 not met.
- [ ] Correct answers in the student's own words are often marked too low.
- [ ] The tutor model writes few usable questions on its own; no picture labelling or syllabus mapping.

## Waiting on people or devices
- [ ] Testing with people: none for now (owner decision).
- [ ] Device checks: `device-queue.md`, run in the Device Validation Round (Part 11.1).

This list starts from what was open at the end of Stage 8. Limits of Stages 0 to 4 are in `PROJECT_LOG.md` and `DECISION_LOG.md`; go through them too when revisiting.

## Stage 11

- A picture whose note page was deleted stays on disk (and in backups) until the notebook is deleted. No version can show it any more.
- Memory over a long session with the models in use, battery and heat: device only (Q-057, Q-058).
- Time to first token was measured with prompts far shorter than a real grounded one.
