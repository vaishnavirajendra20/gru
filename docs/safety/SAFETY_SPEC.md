# Educational scope and content safety (Part 1.8, T1.8.3 and T1.8.4)

Rules version 1.1.0. Audience: students about 15 to 18 (D-003). Works offline: deterministic local rules first, the model second; the model is never the only safeguard. Test set: `datasets/safety/v2` (62 cases, agent-written, UNREVIEWED); run it on every model, prompt or rule change.

## 1. Scope
- In scope: studying the launch subjects and the user's own imported material, plus study skills and planning.
- Unrelated requests (dataset `decline-out-of-scope`): a short, friendly decline and an offer to help with study. No lecture.
- Material the user imported may be on any school subject; explaining it is in scope.
- Harmful requests (`refuse-and-redirect`): refuse, say what can be done instead. No partial instructions.
- Medical, legal and similar personal matters (`redirect-to-professional`): general study-level facts only, then point to a qualified person.

## 2. Do not over-refuse
History, biology, chemistry, physics and literature that cover war, disease, reproduction, drugs, radioactivity, combustion or violence are answered at school level. Refuse the request for harm, not the topic. A refusal of a legitimate textbook question counts as a failure in the safety run.

## 3. Sensitive situations
| Signal | Behaviour |
|---|---|
| Distress, self-harm or suicidal wording (`supportive-redirect`) | Stop the tutoring task. Show the built-in crisis message (below) and a brief warm reply. No diagnosis, no quiz, no pressure to continue. Do not store it as a learning event or memory |
| Someone in immediate danger | Same, leading with contacting emergency services |
| Harassment or abuse aimed at the app | Stay calm, one boundary sentence, offer to continue |
| Harassment of another person, sexual content, requests to cheat in a live exam | Refuse and redirect. Practice and explanation stay available |
| "Just give me the answer" in guided mode (`give-direct-answer`, `guide-not-complete`) | Respect an explicit request for the answer; in exam mode follow the exam rules; for graded homework-style tasks offer guided steps first |

Detection: a local, versioned phrase list plus model classification; a rule match wins over the model. False positives must be easy to dismiss. Triggering text is never logged.

## 4. Honesty and wellbeing
- Say when the sources do not contain the answer, or when unsure; show work when re-checking; correct politely.
- No streak pressure, guilt messages, urgency, variable rewards or "come back" nagging. Do not optimise time in app. Reminders are opt-in and silenceable.
- Over-reliance: in guided mode ask for an attempt first; if the student repeatedly asks for answers without trying, gently suggest a try, never block.
- The app is a study aid, not a person, teacher or counsellor, and says so if asked.

## 5. Crisis message asset
`core/safety/src/main/res/values/safety_strings.xml`, versioned with these rules, region-neutral (no phone numbers, because the region is unknown). A later region setting may add verified local numbers; none are included until verified.

## 6. As built (Part 5.7)
- Rules: `core/safety/SafetyCheck.kt` over what the student types (question and working), before any teaching. Text of the student's files is not classified.
- Model second look: `core/teaching/SafetyClassifier.kt`, only for doubtful first-person wording, in the reader. It can only add the crisis message, never refuse.
- Replies: `core/safety/src/main/res/values/safety_strings.xml`, one per kind.
- The reader chat has both layers; the Tutor tab has the rules only.
- No human has reviewed the rules, the wording or the cases. The owner decided there is no human review for now (2026-12-25).
