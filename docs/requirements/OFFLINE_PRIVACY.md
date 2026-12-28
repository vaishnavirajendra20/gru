# Offline and privacy requirements (Part 1.8, T1.8.1 and T1.8.2)

Status: 2026-12-22. Offline by default (D-018). Since 2026-12-28 (D-128) there is one exception: a cloud model the user adds their own key for and switches on.

## 1. Offline requirements
"Never uploaded" means the app never sends it anywhere, with no setting that turns sending on.

| Feature | Works offline | Optional online use | Content never uploaded |
|---|---|---|---|
| Import (files, camera scan), parsing, OCR | Required | none | files, page images, recognised text |
| Indexing, search, retrieval | Required | none | text, embeddings, queries |
| Explain, Expand, Shorten, Ask, tutoring, hints | Required once a model is installed | none | selections, questions, answers |
| Test generation, grading, Testbook, flashcards, past-paper mode | Required | none | tests, answers, marks |
| Diagrams | Required | none | diagram content |
| Handwriting (on request only) | Required once installed | none | strokes, recognised text |
| Speech in and out | Required once installed; only voices and recognisers that work in airplane mode | none | audio, transcripts |
| Memory, learning profile, revision, study planner | Required | none | all of it |
| Maths verification | Required | none | expressions |
| Backup, restore, export | Required; the user chooses the destination file | none by the app | backup content (encrypted) |
| Model catalogue and import | Required: catalogue built into the app or imported; models imported from a file, checksum-verified | none | everything |
| Crisis-help message, safety rules | Required, built in | none | the triggering text |

Rules:
- No network use unless the cloud model is switched on (D-128); then questions, recent chat, the passages used, and for help or practice the student's answers and noted difficulties go to the chosen company. Nothing is downloaded otherwise.
- No cloud AI provider in the first release. A feature that cannot run on a device says so; it never falls back to a server.
- No accounts, ads, analytics, crash-report upload or remote configuration. Any future feedback or diagnostics export is opt-in, content-free and sent by the user.
- Android cloud backup and device transfer stay disabled (`allowBackup="false"`, exclude rules).

## 2. Data classification
| Class | Data | Storage | Never uploaded | Deleted when |
|---|---|---|---|---|
| Private content | documents, page images, notes, strokes, audio, answers, conversations | app-private storage; encryption for sensitive data where the platform supports it | yes | the user deletes it |
| Derived from content | OCR and recognised text, chunks, embeddings, indexes, summaries, citations, caches | app-private | yes | with its source (the app explains this); student notes are kept unless chosen |
| Learning memory | profile, mastery evidence, misconceptions, preferences, schedule | app-private database; inspectable, correctable, deletable | yes | the user deletes it |
| Secrets | backup key material | Android Keystore; never in code, logs or backups in clear | yes | on reset |
| Operational | settings, model list, content-free logs (ids, counts, durations, error codes) | app-private | not uploaded | log rotation / uninstall |
| Public | models, built-in strategies, sample content | app or downloaded files | n/a | user removes the model |

Audio is deleted after transcription unless the user chooses to keep it. Logs never contain text, questions, answers, handwriting or audio (plan 7.7).

## 3. State of the build (2026-12-22)
The debug build asked for `INTERNET` and carried Google's usage-reporting transport because of ML Kit. ML Kit was removed and the manifest now strips `INTERNET`. The merged debug manifest has five permissions, none of which can send data: `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` (all for WorkManager) and AndroidX's private receiver permission. A release build has not been checked separately.

## 4. How this is verified
`tools/check_permissions.py` on every `check.ps1` run; airplane-mode runs of all core flows and a network audit (Part 11.6, device round); log scanning (Part 11.7).
