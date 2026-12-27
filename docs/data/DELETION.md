# What deletion removes (Part 1.10, T1.10.6)

The app shows this summary before deleting, with counts.

| Deleting a document removes | Keeps (unless the student ticks "also delete") |
|---|---|
| Stored original and page images, versions, pages, sections | Student notes, notebooks and ink (link to the document is cleared and shown as "source removed") |
| Chunks, full-text rows, embeddings, entities and relationships | Tests, answers and marks (their quoted source text is removed) |
| Summaries, context caches, index jobs | Mastery evidence and misconceptions (no document text inside) |
| Citations in chats become "source removed"; quoted passages are blanked | Flashcards the student wrote or edited |
| Untouched generated flashcards and diagrams from that document | Diagrams the student edited |

- Deleting a memory removes the record and its index entry; it is not re-inferred from the same interaction.
- Clearing history removes conversations and summaries; learning evidence stays unless also selected.
- "Erase everything" removes database, files, imported models (optional) and keys.
- Deletion is one transaction for database rows, then file removal, then an orphan sweep on next start. Backups already exported by the student are outside the app and are not changed; the app says so.

**As built (2026-12-28):** removing a file also removes its highlights, the notes on it, all its revision cards (written ones too) and its mastery evidence, and the removal dialog says so. Conversations and saved tests stay. The table above is the target; keeping that learning data needs a database change and an owner decision.
