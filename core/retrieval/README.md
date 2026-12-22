# :core:retrieval

**Purpose:** Keyword and vector search, hybrid fusion, filters, reranking, context assembly and citations.

**Public API:** `KeywordRetriever` (FTS5 search over imported chunks, ranked, with snippets). `EmbeddingIndexer`, `VectorIndex` (`FlatVectorIndex`) `HybridRetriever` (keyword and vector results merged by rank) and `GroundedAnswerer` (answers from the files with checked citations).

**Invariants:** Citations are valid only for chunks that were in the supplied context.
