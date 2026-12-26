# Architecture (Part 1.10, T1.10.1)

Updated at Part 11.1. It describes what goes where. Rules are enforced by `tools/arch-tests`.

## Layers
```mermaid
flowchart TD
  APP[app: shell, navigation, dependency injection] --> FEAT[feature/*: screens and view models]
  APP --> AI[ai/*: provider implementations]
  FEAT --> CORE[core/*: domain, data, orchestration]
  FEAT --> UI[ui/common: screen pieces more than one feature shows]
  UI --> CORE
  AI --> API[core/ai-api: interfaces]
  CORE --> API
  CORE --> MODEL[core/model: pure types]
  API --> MODEL
  CORE --> DB[core/database: Room, only DB access]
  CORE --> FS[core/storage: only file writes]
```

## Module graph (main dependencies)
```mermaid
flowchart LR
  subgraph features
    dashboard; library; reader; notebook; tutor; testbook; diagram_ui[diagram]; voice_ui[voice]; progress; settings
  end
  subgraph core
    ingestion --> retrieval --> memory --> teaching
    teaching --> reliability --> verification
    assessment; handwriting; diagram; voice; learning; safety; backup; device
    equations; modelmanager
  end
  subgraph ai
    litert; embedding; ocr; speech; ink; math
  end
  features --> core
  features --> ui[ui/common]
  ui --> core
  ai --> aiapi[core/ai-api]
  core --> aiapi
```
The empty `ai/llamacpp`, `ai/aicore` and `feature/onboarding` modules were removed at Part 11.1 (D-117): no provider was built in the first two (D-018), and first-run screens are part of Part 11.9, which can add the module with them. Debug builds hold one test hook, `app/src/debug/.../Workbench.kt`, which gives instrumented tests the app's own wired objects.

## Import
```mermaid
sequenceDiagram
  participant U as Student
  participant I as ingestion
  participant S as storage
  participant O as OCRProvider
  participant E as EmbeddingProvider
  participant D as database
  U->>I: pick file
  I->>S: validate, copy, hash (original kept)
  I->>D: Document, DocumentVersion, IndexJob (WorkManager)
  loop each page, resumable
    I->>I: extract text, or render page
    I->>O: recognise if no text
    I->>D: pages, sections, chunks, FTS rows
    I->>E: embed chunks
    I->>D: vectors with model version
  end
```

## Retrieval and answer
```mermaid
flowchart TD
  Q[question or selection] --> SAFE{safety rules}
  SAFE -- distress or harm --> FIXED[fixed message or refusal]
  SAFE --> R[FTS + vector search, rank fusion]
  R --> T{dense or reranker score above threshold?}
  T -- no --> ABS[say it is not in your material]
  T -- yes --> CP[context package with labelled evidence + relevant memory]
  CP --> PD[policy decision, validated]
  PD --> LM[LanguageModelProvider, streamed, one model at a time]
  LM --> V[reliability: schema, citation and quote check, maths engine]
  V --> UI[answer with citations]
```

## Memory update
```mermaid
flowchart LR
  EV[typed interaction event] --> C[classify: preference, goal, evidence, misconception, session]
  C --> O[origin: explicit, observed, inferred]
  O --> M{equivalent record exists?}
  M --> W[append, update, qualify or supersede in one transaction]
  W --> IX[update index later]
```
Model text is never written as a fact by itself.

## Test generation and grading
```mermaid
flowchart LR
  CFG[test config + selected material] --> GEN[model, constrained output]
  GEN --> CHK[check: schema, unique options, answer key against source, maths engine]
  CHK -- fail --> GEN
  CHK --> TAKE[student answers; key hidden]
  TAKE --> GR[rubric grading; rules for MCQ and numbers]
  GR --> TB[Testbook: wrong and missed points]
  TB --> EVI[mastery evidence and revision items]
```

## Handwriting (on request only)
```mermaid
flowchart LR
  INK[strokes saved as drawn] --> ASK{student asks}
  ASK --> REC[recogniser: NOT CHOSEN]
  REC --> CONF[student sees and corrects the reading]
  CONF --> CHECK[step check or explanation]
```
Strokes, recognised text and interpretation are separate records. If no recogniser is found, the student types or confirms the text instead.

## Voice
```mermaid
flowchart LR
  MIC --> STT[whisper.cpp] --> EDIT[editable transcript + current selection] --> ANSWER[answer flow]
  ANSWER --> TTS[offline system voice, stoppable]
```
The language, speech and embedding models are not run at the same time unless measured safe.
