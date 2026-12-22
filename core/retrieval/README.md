# :core:retrieval

**Purpose:** Keyword and vector search, hybrid fusion, filters, reranking, context assembly and citations.

**Public API:** `KeywordRetriever` (FTS5 search over imported chunks, ranked, with snippets). `EmbeddingIndexer`, `VectorIndex` (`FlatVectorIndex`) and `HybridRetriever` (keyword and vector results merged by rank).

**Invariants:** Citations are valid only for chunks that were in the supplied context.
