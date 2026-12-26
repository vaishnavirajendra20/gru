# Model catalogue (Part 11.2)

Catalogue version 1.5.0, shipped inside the app as `core/model/src/main/resources/model_catalog.json`. The app downloads nothing: a model file is copied to the device and imported. A file is accepted only if its size and SHA-256 match.

| Model | Id | Used for | File | Device memory | Licence | From |
|---|---|---|---|---|---|---|
| Qwen3 0.6B | `qwen3-0.6b-int8` | Tutor (explains, answers, marks) | 585 MB | 3.5 GB | apache-2.0 | huggingface.co/litert-community/Qwen3-0.6B, converted from Qwen/Qwen3-0.6B (Alibaba Cloud) |
| Question writer (Qwen3.5 0.8B) | `qwen35-0.8b-questions` | Writes test questions | 464 MB | 3.5 GB | apache-2.0 | huggingface.co/litert-community, Qwen3.5 0.8B converted from Qwen (Alibaba Cloud), revision 425f6cc4 |
| Handwriting reader: words | `ppocrv6-medium-rec` | Reads handwriting | 73 MB | 3 GB | apache-2.0 | huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx (inference.onnx) |
| Handwriting reader: maths, 1 of 2 | `texteller3-encoder` | Reads handwriting | 84 MB | 4 GB | apache-2.0 | huggingface.co/onnx-community/TexTeller3-ONNX (onnx/encoder_model_int8.onnx), from OleehyO/TexTeller |
| Handwriting reader: maths, 2 of 2 | `texteller3-decoder` | Reads handwriting | 218 MB | 4 GB | apache-2.0 | huggingface.co/onnx-community/TexTeller3-ONNX (onnx/decoder_model_int8.onnx), from OleehyO/TexTeller |
| MiniLM search model | `all-minilm-l6-v2-int8` | Search by meaning | 22 MB | 2 GB | apache-2.0 | huggingface.co/sentence-transformers/all-MiniLM-L6-v2 (onnx/model_qint8_avx512.onnx) |
| Equation reader 1 of 2: looks at the formula | `pix2text-mfr-encoder` | Reads printed equations | 83 MB | 2 GB | mit | huggingface.co/breezedeus/pix2text-mfr-1.5 (encoder_model.onnx) |
| Equation reader 2 of 2: writes it out | `pix2text-mfr-decoder` | Reads printed equations | 31 MB | 2 GB | mit | huggingface.co/breezedeus/pix2text-mfr-1.5 (decoder_model.onnx) |
| Scan reader 1 of 2: finds lines | `ppocrv5-mobile-det` | Reads scans and photos | 5 MB | 2 GB | apache-2.0 | huggingface.co/PaddlePaddle/PP-OCRv5_mobile_det_onnx (inference.onnx) |
| Scan reader 2 of 2: reads English | `ppocrv5-en-mobile-rec` | Reads scans and photos | 7 MB | 2 GB | apache-2.0 | huggingface.co/PaddlePaddle/en_PP-OCRv5_mobile_rec_onnx (inference.onnx) |
| Speech reader 1 of 2: listens | `whisper-base-en-encoder` | Spoken questions | 22 MB | 3 GB | apache-2.0 | huggingface.co/onnx-community/whisper-base.en (onnx/encoder_model_quantized.onnx), from openai/whisper-base.en |
| Speech reader 2 of 2: writes it out | `whisper-base-en-decoder` | Spoken questions | 51 MB | 3 GB | apache-2.0 | huggingface.co/onnx-community/whisper-base.en (onnx/decoder_model_merged_quantized.onnx), from openai/whisper-base.en |

The reranker the plan lists is not in the catalogue: none is used (retrieval is keyword and vector search merged by rank). The maths engine and the text-to-speech voice are the app's own code and Android's voices.

## What to install on which tier

**DRAFT.** No tier has been measured on a real device yet (D-010), so these follow from the memory each model asks for and from emulator runs, and are not support claims. The device round (Q-012, Q-024) is what settles them.

| Tier (device memory) | Install | Size |
|---|---|---|
| Below 3.5 GB | Not supported | - |
| Entry (3.5 to 6.5 GB) | Tutor and search; scan readers if pages are photographed | 607 MB, 619 MB with scans |
| Mid (6.5 to 10.5 GB) | The above and any optional reader wanted | up to 1,646 MB with everything |
| High (10.5 GB and more) | Everything | 1,646 MB |

One language model is in memory at a time. A second, smaller model writes test questions by taking the tutor's place while it works.

## Safety of model operations

| Operation | What protects the student | Checked by |
|---|---|---|
| Import | Size and SHA-256 must match; the file appears only when whole; a stopped copy carries on | `ModelManagerTest` |
| Update and roll back | The old version stays until deleted; either can be chosen | `ModelVersionsTest` |
| Removal | Unloads first; nothing of the student's is touched | `ModelManagerTest` |
| Search model change | Old vectors are kept until every passage has a new one | `EmbeddingIndexer` tests |
| Low memory or storage | Loading is refused or warned about, in words | `ModelManagerTest` |
| Crash while loaded | The next start says so and does not load by itself | `ModelLifecycleTest` |
