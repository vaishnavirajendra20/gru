# Product brief (owner's description)

An AI platform that helps people learn concepts. Instead of lowering a person's intellectual capability, it boosts it through proven learning techniques. It is especially useful on tablets, or for anyone who studies on a device.

The AI is built in and runs mainly on the device's own processing power (local, offline). The local model follows built-in rules that keep it on track and make it a better explainer. These rules are researched online while the app is being built, written in our own words, versioned, and stored with the app.

## Features

When the user highlights something, they choose an action to learn that concept:

- **Explain**: the highlighted text is explained by the AI.
- **Test**: the AI generates questions from the highlighted text or given material. The user picks MCQs or comprehensive answers. For comprehensive answers the user writes by hand on screen. The screen is tracked for signs of cheating. Difficulty increases level by level, and questions make the user think and write out their reasoning. Responses are saved. Instead of a marking scheme, the AI lists everything the user got wrong and everything they missed. All of it is saved in a testbook.
- **Draw a visual graph**: if a topic has many branches, the AI builds a graph to make the concept easier to grasp.
- **Expand**: make the content under a topic larger.
- **Shorten**: make the content under a topic smaller.
- **Ask a doubt by microphone**: the user speaks a doubt. The AI answers in generated audio or text, and follow-up questions can be asked until the concept is clear.

## Writing and files

- The user writes directly on the screen. The AI analyses and understands the handwriting only when asked.
- The user creates books/files. The AI analyses each file as a whole, remembers the important things and references in that file, and uses that knowledge later.

## Where each requirement lives in `AI_BUILD_PLAN.md`

| Requirement | Parts |
|---|---|
| Runs on the device, offline | Stage 2 (local engine), Stage 11 (offline validation) |
| Local model follows researched rules to explain better | 1.9 (incl. T1.9.6 explainer rulebook), 5.2, 5.3, 5.8 (incl. T5.8.6 optional tuning), 6.9 |
| Highlight then choose an action | 4.3, 4.5, 5.1 |
| Explain / Expand / Shorten | 5.3, 5.4 |
| Test: MCQ and comprehensive, rising difficulty | 7.1-7.6 |
| Handwritten answers | 4.7, 7.7, 8.x |
| Cheating tracking during tests | 7.7 (T7.7.4) |
| List of wrong and missed points, saved in testbook | 7.8 (T7.8.6), 7.9 |
| Visual graph | 9.1-9.6 |
| Microphone doubts, spoken or text answers, follow-ups | 9.7-9.9, 5.7 |
| Handwriting analysed only on request | 8.3, 8.8 |
| Files analysed as a whole, key points remembered | 3.3 (document summary and concepts), 5.9, 10.x (memory, concept graph) |
