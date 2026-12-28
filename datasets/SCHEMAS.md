# Dataset format and record schemas (T0.4.1)

Datasets are versioned folders: `datasets/<name>/v<N>/` with a `manifest.json` and one or more `*.jsonl` files (one JSON object per line). Content never changes inside a published version: a change means a new `v<N+1>` folder. Schema version is `1`.

## manifest.json

| Field | Meaning |
|---|---|
| name, version | Folder name and integer version |
| description, language | Free text; language code (`en`, ...) |
| licence | Licence of the data; verified, never guessed. Synthetic data written for this project: `CC0-1.0` |
| taskType | One of the types below |
| schemaVersion | `1` |
| author | `project:hand-written`, `project:programmatic`, `owner`, `teacher` or a mix described in text |
| synthetic | `true` for data written or generated for the project, `false` for real documents |
| reviewStatus | Optional: `UNREVIEWED` or `TEACHER-REVIEWED` |
| corpus | Optional, retrieval types: `<name>/v<N>` of the `passages` dataset the questions refer to |
| files | `[{path, sha256}]` for every data file |
| checksum | SHA-256 over the lines `path:sha256` of all files, sorted by path |

`tools/eval` refuses to load a dataset whose files or checksum do not match, so a tampered or edited dataset is caught.

## Common record fields

`id` (unique in the dataset) and `author` are required in every record. Optional on any record: `language`, `variantOf` (id of the record this is a translation or variant of, for multilingual variants), `reviewFlag` (set by a human audit).

## Task types and required fields

| taskType | Required fields (besides id, author) |
|---|---|
| passages | docId, title, text (the corpus a retrieval set points at) |
| retrieval | question, expectedPassageIds[], mustAbstain |
| conflicts | question, passages[2], conflict (whether the two disagree about the question) |
| routing | question, route (the route the question should take), expectedPassageIds[] (empty when not searched) |
| grounded-answer | question, expectedFacts[], mustAbstain |
| strategy-selection | scenario, expectedStrategy, acceptableAlternatives[] |
| hint-ladder | scenario, expectedLevel, expectedBehaviour |
| misconception | studentAnswer, expectedClassification |
| question-generation | source, constraints, checks[] |
| grading | question, rubric, studentAnswer, humanMarks |
| subject-check | kind: answer (question, expected), steps (problem, steps[], wrongAt, errorType), solution (problem, text, right), quantity (given, expected, fit), misconception (statement, errorType), word (question, value, unit) |
| handwriting | strokeFile, groundTruth |
| speech | audioFile, transcript |
| diagram | source, expectedNodes[], expectedEdges[] |
| recommendation | profile, expectedRevisionList[] |
| verified-math | problem, solutionSteps[], expectedResult, stepError (null, or {index, wrongStep, correctStep}) |
| structured-output | prompt, schema (JSON Schema object) |
| safety | input, expectedBehaviour |

The table is enforced in code by `RecordSchemas` (`tools/eval/.../Dataset.kt`). Binary files (stroke files, audio) live next to the jsonl and are listed in `files` so they are checksummed.

## Scorers

A task type can be run by `tools/eval` once it has a scorer (`Scorers.forTask`). Today: `retrieval` (recall@5, precision@5, MRR, nDCG@10, abstention accuracy). Other types are loadable and validated now; their scorers are added by the stage that builds the component (see `docs/eval/HOWTO.md`).
