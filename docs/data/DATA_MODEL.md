# Data model draft (Part 1.10, T1.10.2)

Room over bundled SQLite (FTS5 checked on the emulator). Draft: exact columns are fixed when each part builds its tables. Today the database holds only a probe table.

## Conventions
- Primary key `id` TEXT (UUID). Every row: `createdAt`, `updatedAt` (epoch ms UTC). Derived rows also carry the version of what produced them.
- Foreign keys on, indexed. Large binaries (files, page images, audio, strokes blobs over a measured size) live in `core/storage`, referenced by path and hash.
- "cascade" = deleted with the parent; "keep" = survives, reference cleared.

## Entities
| Entity | Main fields (besides id, timestamps) | Keys and indexes | Part |
|---|---|---|---|
| UserSettings | theme, teachingMode, level, speech options (DataStore, not Room) | - | 4.x |
| UserPreference | key, value, origin, confidence | unique key | 10.1 |
| Document | title, type, storagePath, contentHash, state | unique contentHash | 3.1 |
| DocumentVersion | documentId, hash, parserVersion, pageCount, isCurrent | documentId | 3.1 |
| DocumentPage | versionId, number, textSource(embedded/ocr), ocrConfidence, imagePath? | versionId+number | 3.2 |
| DocumentSection | versionId, parentId, title, level, order, pageStart, pageEnd | versionId, parentId | 3.3 |
| DocumentChunk | see below | see below | 3.4 |
| DocumentEntity | versionId, name, kind, chunkId | name | 9.1 |
| DocumentRelationship | fromEntityId, toEntityId, relation, origin, chunkId | fromEntityId, toEntityId | 9.1 |
| EmbeddingMetadata | chunkId, modelId, modelVersion, dimensions, vector (int8 blob) | unique chunkId+modelVersion | 3.6 |
| Conversation | documentId?, title | documentId (keep) | 2.5 |
| ConversationMessage | conversationId, role, text, citations JSON, order | conversationId+order | 2.5 |
| SessionSummary | conversationId, text, coveredUpTo | conversationId | 2.5 |
| MemoryRecord | see below | category, conceptId | 5.9, 10.1 |
| LearningGoal | text, targetDate?, state | state | 10.2 |
| Concept | name, subject, origin | subject+name | 10.3 |
| ConceptMasteryEvidence | conceptId, attemptId, kind, score, weight | conceptId | 10.3 |
| Misconception | conceptId, description, status, count, lastSeenAt | conceptId | 10.4 |
| StudentAttempt | questionRef?, chunkId?, answer, hintLevel, outcome, strategyId | createdAt | 5.5 |
| Test | config JSON, mode, startedAt, submittedAt, integrityFlags JSON | submittedAt | 7.1 |
| TestQuestion | testId, type, text, sourceRefs, rubric, answerKey, order | testId | 7.2 |
| TestAnswer | questionId, text or strokesRef, submittedAt | questionId | 7.7 |
| TestEvaluation | answerId, points, missedPoints, wrongPoints, graderVersion, confidence | answerId | 7.8 |
| RevisionItem | conceptId or questionId, dueAt, interval, ease, lapses | dueAt | 10.6 |
| TeachingStrategy | id@version (read from assets, not edited) | id+version | 5.8 |
| TeachingStrategyOutcome | strategyId, version, attemptId, outcome | strategyId | 5.8 |
| ModelAsset | kind, name, version, path, sha256, bytes, licence, state | kind, unique sha256 | 2.9 |
| IndexJob | versionId, stage, progress, lastError, attempt | versionId | 3.1 |
| BackupRecord | createdAt, destinationName, schemaVersion, checksum | createdAt | 10.1 |

Reading place (page, scroll, seconds read) and Bookmark (document, page) were added in Part 4.3; a selection is a SourceRef with a character range and boxes.

Annotation (document, version, page, type, colour, line boxes as page fractions, words, surrounding text, note) was added in Part 4.4 (D-049).

Notebooks and strokes (not in the master list) are added in Parts 4.6 and 4.7. Built in 4.6 (D-051): Notebook, NotePage, NoteBlock, NoteSnapshot. Still to come: InkPage, InkStroke(points with time and pressure), RecognizedText(strokeRefs, text, confidence, recogniserVersion), Flashcard, Diagram(graph JSON per plan 8.7).

## DocumentChunk
`id, documentId, documentVersionId, sectionId, pageStart, pageEnd, sectionPath, blockType, text, confidence, prevChunkId, nextChunkId, parentChunkId, order, embeddingModelId, embeddingModelVersion, parserVersion, chunkingVersion, indexVersion, contentHash`.
Indexes: (documentVersionId, order), sectionId, contentHash. Full-text table (FTS5) over `text`, kept in step by the same transaction.

## Memory provenance
`MemoryRecord: id, category(document|learning|preference|session|teaching_outcome), content(JSON), origin(explicit|observed|inferred), createdAt, lastConfirmedAt, sourceInteractionId, sourceRef?, confidence, userEditable, supersededBy?, version`. Contradictions supersede; nothing is silently overwritten.

## Migrations
Room `exportSchema` on; every schema change has a written migration and a test from each earlier version; no destructive fallback. Indexes and vectors are derived and rebuildable; originals and student work are not. Bump `dbSchema` in `versions.json`.

Built in schema 3 (Part 2.11): a minimal `document` (with `state` and `error`) and `document_page` keyed by document and number. Part 3.1 adds versions with a migration.

Schema 4 (Part 2.12): a minimal `document_chunk` (document, page, position, heading, text) and the FTS5 table `chunk_index`, filled by triggers. Sections and the other columns above come with Part 3.4.

Schema 5 (Part 2.13): `chunk_embedding` (chunk, model and version, int8 vector), removed with its chunk. The upgrade drops existing chunks so they are cut again at 500 characters.
