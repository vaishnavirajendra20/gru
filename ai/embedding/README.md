# :ai:embedding

**Purpose:** Embedding model provider.

**Public API:** `OnnxEmbeddingProvider` (all-MiniLM-L6-v2 on ONNX Runtime, D-031), `WordPieceTokenizer`.

**Invariants:** Implements core:ai-api only. The model file is imported by the student; only its vocabulary is in the app.
