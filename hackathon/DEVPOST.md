## Inspiration

Students are studying with AI more and more, but too often it does the thinking for them. You paste a question, copy the answer and learn very little. The answer may not match your textbook, and using it usually means being online and sending your work away.

We wanted the opposite: AI that leaves you **more** capable, not less. That became our slogan:

> **Think BETTER. Learn BETTER. Become BETTER.**

## What it does

GRU is an Android tablet study app for students aged 12 to 18, focused on maths, physics and chemistry. You bring your own notes and books, and an AI **on your device** helps you learn from them.

- **Your library:** import PDF, Word, slides, pictures or camera scans, and search across all of it.
- **Explain anything:** highlight a line and tap Explain, Expand or Shorten. Answers quote your own file and page, and GRU says when your files don't hold the answer.
- **Hints first:** step-by-step hints before any solution, and it points out where your working went wrong.
- **Tests and marking:** tests built from your chapters, with feedback on what you got wrong and missed, saved in a testbook.
- **Diagrams:** mind maps, concept maps and flowcharts, with each idea traced to its source.
- **Handwriting:** solve by hand; GRU reads it only when you ask and marks the first wrong line.
- **Progress and revision:** tracks what you have *shown* you know, not just what you have read.
- **Private and accessible:** works offline with no account, with voice input, read aloud, dark mode, high contrast and a dyslexia-friendly font.

## How we built it

GRU is written in **Kotlin** with **Jetpack Compose**, using Room for storage and a multi-module architecture.

All the core AI runs on the device:

| Job | What we used |
|---|---|
| Tutor | Qwen3 0.6B on LiteRT-LM |
| Test question writing (optional) | Qwen3.5 0.8B |
| Search by meaning | MiniLM on ONNX Runtime, combined with keyword search |
| Reading handwriting and scans | PP-OCRv6 (words) and TexTeller (maths) |
| Speech to text | Whisper base.en |

Our main design rule: **the model is never trusted on its own.** Ordinary code checks what it says.

- A sentence in an answer is removed if fewer than half of its longer words appear in the cited passages, or if it contains a number that is in neither those passages nor the question.
- The quote under an answer is picked by the app from your file, so the model cannot misquote it.
- Maths is checked by our own exact rational-polynomial engine.

Revision is scheduled by simple, visible rules. The gap before you see a card again starts at 1 day, then 3, and then grows:

$$
g_n = 2.5 \times g_{n-1}
$$

It is never longer than 180 days or half the time left before your exam, and a wrong answer brings the card back tomorrow.

The suggested daily study goal, in minutes, is based on \\(m\\), the median of your last seven study days:

$$
G = \min\bigl(60,\ \max(10,\ m + 5)\bigr)
$$

An optional cloud mode lets an adult or guardian-approved user add their own API key. It is off by default, every screen shows when it is on, and we have not yet tried it with a real key.

## Challenges we ran into

- **A small model makes mistakes.** In our first run, Qwen3 0.6B wrote a usable test question only 12 times in 100. We now build questions from the text by rules first, and use the larger 0.8B model, which passed 35 times in 100, for writing.
- **Trusting quotes.** The model often withheld or misquoted passages, so we let the app pick the quote. On our set of 30 questions, answered questions rose from 20 to 25.
- **Staying truly offline.** A library we had added but never used brought in internet access and usage reporting. We removed it and added a build check on app permissions.
- **Messy handwriting.** With jittery test strokes, the maths reader got only 15% of formulas right. Averaging nearby points raised it to about half, but hurt neat writing, so we left strokes as drawn. Maths reading is still our weakest part, so GRU asks you to confirm what it read.
- **Failing safely.** A full disk could close or freeze the app. We fixed it so the app stays open and tells you the change was not saved.

## Accomplishments that we're proud of

- A full study workflow, from importing a file to revision, that runs on the device.
- Answers you can check for yourself, with the quote and page.
- A maths engine that got 60 of 60 problems right and caught 20 of 20 planted step errors on our own test set.
- An app that would rather say "I can't check this" than guess.

## What we learned

- With a small on-device model, the code around it matters as much as the model.
- Rules often beat generation: they are faster, predictable and easy to test.
- Reading is not the same as learning. Only an answer shows what someone knows.
- Honest limits build more trust than confident guesses.
- Test the failures too: full storage, force-closes and missing models.

## What's next for GRU

GRU has been tested only on an emulator and a PC so far, mostly on test cases we wrote ourselves. Next we want to:

- try it on real tablets with a stylus;
- test it with students and have teachers review the teaching content and marking;
- improve handwritten maths reading, diagram links and safety handling;
- make adding the AI models easier;
- add more subjects and languages.

**Think BETTER. Learn BETTER. Become BETTER.**
