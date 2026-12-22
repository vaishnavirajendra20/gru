# Specialized components (Part 1.7)

Date: 2026-12-22. Status: **PROVISIONAL**. All measurements are **HOST-ONLY** (PC CPU, 4 threads, or JVM). Nothing was measured on a phone or tablet (D-010). The retrieval set is small (50 passages, 120 questions), synthetic and easy, the OCR pages are rendered images and the speech is Windows voices, so treat all scores as a first filter, not as expected app quality.

Run: `docs/spikes/code/specialized/run_specialized.py <retrieval|vec|ocr|stt>` in `E:\gru-models\venv` (needs `tokenizers<1`); search speed: `docs/spikes/code/vector-bench/FlatScan.java`. Raw results: `docs/models/results-specialized/`. Downloads with revisions and checksums: `docs/models/downloads-specialized.json`.

## Picks
| Component | Provisional pick | Alternative | Provider interface |
|---|---|---|---|
| Embeddings | all-MiniLM-L6-v2, int8 ONNX (23 MB) | e5-small-v2, bge-small-en-v1.5 | EmbeddingProvider |
| Vector search | Own flat scan over int8 vectors | sqlite-vec | retrieval (behind VectorIndex) |
| Reranker | Optional, off by default: ms-marco-MiniLM-L6-v2 int8 (23 MB) | none | RerankingProvider |
| OCR | PaddleOCR models on ONNX Runtime | ML Kit Text Recognition (see privacy point) | OCRProvider |
| Handwriting (text) | ML Kit Digital Ink, pending the privacy decision | none verified | HandwritingRecognitionProvider |
| Handwriting (maths) | **none found** | - | HandwritingRecognitionProvider |
| Speech to text | whisper.cpp tiny.en (78 MB) | base.en q5 (60 MB), Android recogniser | SpeechToTextProvider |
| Text to speech | Android TextToSpeech, offline voices only | Kokoro-82M via sherpa-onnx | TextToSpeechProvider |
| Maths verification | In-house exact engine (D-009) | - | MathProvider |

## Embeddings and reranker (seed retrieval set)
| System | recall@1 | MRR | abstain balanced accuracy | ms per query |
|---|---|---|---|---|
| BM25 (keyword only) | 0.92 | 0.960 | 0.845 | 0.2 |
| all-MiniLM-L6-v2 int8 | 1.00 | 1.000 | 0.990 | 1.2 |
| e5-small-v2 int8 | 0.98 | 0.987 | 0.960 | 2.6 |
| bge-small-en-v1.5 fp32 | 0.96 | 0.980 | 0.965 | 4.7 |
| any of the three + BM25 + reranker | 1.00 | 1.000 | 0.995 | about 70 |

- recall@5 was 1.00 for every system.
- "Abstain balanced accuracy" uses a threshold on the top score fitted on the same set, so it is optimistic. It is the signal D-016 asks for: the dense similarity or the reranker score works. The rank-fusion score (dense + BM25) does **not** (0.79 to 0.86), so take the abstention score from the dense or reranker step.
- Embedding a passage took 2.7 ms (MiniLM), 5.9 ms (e5) and 8.3 ms (bge).
- All three are 384-dimensional. Licences: MiniLM Apache-2.0, e5 and bge MIT (Hugging Face tags).
- Multilingual models were not tested: the launch language is English only (D-004).
- EmbeddingGemma not tested (Gemma licence terms).

## Vector search (384 dimensions, top 10, single thread)
| Vectors | Flat float32 p50 | Flat int8 p50 | sqlite-vec float p50 |
|---|---|---|---|
| 10,000 | 3.4 ms | 2.2 ms | 5.5 ms |
| 100,000 | 33 ms | 21 ms | 53 ms |
| 1,000,000 | 324 ms (1465 MB) | 222 ms (366 MB) | not run |

- int8 kept 97% of the float top 10 (random vectors; recheck with real embeddings).
- sqlite-vec (MIT / Apache-2.0) is pre-v1, has no official Android artifact found (we would build the `.so` per ABI) and would need `androidx.sqlite` BundledSQLiteDriver `addExtension` (2.6.0 or newer); whether Room works with that is unconfirmed. It gives no speed gain here, so start with the flat scan and no native code. No ANN index is needed at the expected library size; revisit above about 100,000 passages or if the device is too slow.

## OCR (10 rendered pages)
| Pages | Character error rate (spaces ignored) | Word error rate | s per page |
|---|---|---|---|
| clean, 150 dpi | 0.1% | 0.6% | 1.0 |
| degraded, 100 dpi (rotation, blur, noise, JPEG) | 11.2% | 91.9% | 1.2 |

- On degraded pages most words run together (spaces are lost), which would break search and reading. Needed before use: deskew, upscaling, or a word-splitting step, then a test on **real** scans (gate HG-0-4-1).
- Tested with `rapidocr-onnxruntime` 1.2.3 (Apache-2.0); a newer release may differ. Tesseract was not tested (needs a system install).
- ML Kit (bundled about 4 MB per script per architecture) cannot be run on the PC.
- Equations, tables and diagrams were not evaluated.

## Speech to text (30 questions, synthetic voices)
| Model | Word error rate | Real-time factor (PC) |
|---|---|---|
| whisper tiny.en | 3.6% | 0.18 |
| whisper base.en q5 | 5.4% | 0.38 |

- Errors are mostly maths speech ("a(b + c)", "a^m") and names. Some are spelling variants (neutralisation).
- Real student speech, accents and noise are untested. A tablet will be much slower.
- Android's recogniser is not guaranteed to be offline (its class documentation says audio is likely streamed to servers), and the on-device variant needs API 31 while minSdk is 26.

## Text to speech
Not tested (needs a device). Use Android voices for which `Voice.isNetworkConnectionRequired()` is false, and confirm in airplane mode. Kokoro-82M is Apache-2.0; whether its Android path needs GPL espeak-ng is unconfirmed, so it cannot ship until that is checked. The `piper-tts` package is GPL-3.0 and is excluded.

## Handwriting and maths recognition
- No handwriting samples exist, so nothing was measured (needs owner samples and a stylus, queue Q-004).
- ML Kit Digital Ink works offline, downloads a language pack, returns ranked candidates, and documents **no maths recognition**.
- The only offline handwritten-maths model found (one search, not exhaustive) is non-commercial (CC BY-NC 4.0). **Risk:** maths handwriting checking (Part 8.5) has no component yet. Fallbacks: type or confirm the recognised line, or train/convert an open model later.

## Privacy point for Part 1.8 (ML Kit)
Google's ML Kit terms say input data stays on the device, but the APIs may contact Google servers and **send performance and usage metrics**, and the app must tell users. No opt-out was found in the pages read. That affects both OCR and handwriting. Decide in Part 1.8 whether this is acceptable for an offline app.

## Sources (read 2026-12-22)
developers.google.com/ml-kit (digital ink, text recognition v2, terms); developer.android.com (SpeechRecognizer, Voice, BundledSQLiteDriver); github.com/asg017/sqlite-vec; github.com/k2-fsa/sherpa-onnx; huggingface.co (model cards and listings above).
