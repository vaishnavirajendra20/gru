# Licence inventory (Part 1.8, T1.8.6)

Updated 2026-12-28. Libraries are listed automatically in `dependencies.md` (`tools\check.ps1`, denylist in `tools/licence_denylist.txt`). This file covers what that report cannot see: models, voices, engines and assets. "Card" means the licence tag or card was read, not the LICENSE file. **No model file is bundled. The models the app accepts are listed in `docs/models/CATALOGUE.md`.**

| Component | Status | Licence | Commercial use | Redistribute | Attribution / conditions | Checked |
|---|---|---|---|---|---|---|
| Qwen3.5 0.8B, 2B | shortlisted (D-016) | Apache-2.0 | yes | yes | licence copy, notices, state changes | card |
| Qwen3 0.6B (`.litertlm` from litert-community) | catalogue, interim (D-021) | Apache-2.0 | yes | yes | licence copy (bundled), copyright Alibaba Cloud, source and conversion shown in the app | card and base-model LICENSE file |
| Gemma 4 E2B | shortlisted | Apache-2.0 | yes | yes | same; OPEN: whether Google's Prohibited Use Policy applies | card and licence page |
| all-MiniLM-L6-v2 | pick (D-017) | Apache-2.0 | yes | yes | same | card |
| ms-marco-MiniLM-L6-v2 | optional reranker | Apache-2.0 | yes | yes | same | card |
| e5-small-v2, bge-small-en-v1.5 | alternatives | MIT | yes | yes | keep notice | card |
| PaddleOCR models (via RapidOCR) | OCR candidate | Apache-2.0 | yes | yes | licence copy | package listing; model files' own licence UNVERIFIED |
| Pix2Text-MFR 1.5 (`breezedeus/pix2text-mfr-1.5`) | catalogue, optional (D-073); not bundled, its token list is | MIT | yes | yes | keep notice; training data not named by the card | card |
| KaTeX 0.19.1 (script, styles, fonts) | bundled (D-073) | MIT | yes | yes | licence copy bundled | LICENSE file in the npm package |
| ONNX Runtime | planned | MIT | yes | yes | keep notice | package listing |
| Whisper base.en int8 (`onnx-community/whisper-base.en`, from `openai/whisper-base.en`) | catalogue, optional (D-101); not bundled, its vocabulary is (`ai/speech`) | Apache-2.0 (base model card); the conversion states none; Whisper's code and weights are also released MIT | yes | yes | keep notice | base model card; the conversion's own terms UNVERIFIED |
| Moonshine tiny and base, Whisper tiny.en | compared, not used (D-101) | MIT / Apache-2.0 | yes | yes | - | card |
| Speech test recordings (LibriSpeech sample, Common Voice accents) | test only, never in the repository or the app | CC BY 4.0 / CC0 as published upstream | - | not shipped | credited in `datasets/speech/v1/README.md` | upstream terms; the mirrors used were not checked separately |
| Kokoro-82M, sherpa-onnx | TTS alternative | Apache-2.0 | yes | yes | espeak-ng (GPL) dependency UNCONFIRMED: do not ship | card |
| LiteRT-LM | runtime | Apache-2.0 | yes | yes | licence copy | dependency report |
| llama.cpp | fallback runtime | MIT | yes | yes | keep notice | D-015 |
| ML Kit (all) | removed, D-018 | Google ML Kit terms | - | - | added INTERNET and usage reporting | terms page |
| Maths engine | own code | project | - | - | - | D-009 |
| App icon | own drawable | project | - | - | - | repository |
| OpenDyslexic Regular and Bold (`app/src/main/res/font`) | bundled, chosen in settings (Part 4.9); owner approved 2026-12-24 | SIL OFL 1.1, Reserved Font Name "OpenDyslexic" | yes, not sold on its own | yes (a changed font must be renamed) | licence text (in `assets/licences`), credit in settings | OFL.txt at github.com/antijingoist/opendyslexic, commit 1824da5; files unchanged |
| Inter and JetBrains Mono, variable (`ui/common/src/main/res/font`) | bundled, the app's face and its technical text (D-129); owner approved 2026-12-28 | SIL OFL 1.1 | yes, not sold on their own | yes | licence texts (in `assets/licences`) | github.com/google/fonts, `ofl/inter` and `ofl/jetbrainsmono`; files unchanged, renamed |
| Other fonts, sounds | system fonts; no sounds | - | - | - | - | repository |
| Datasets in repo | project-written | CC0 | - | not shipped | - | manifests |
| Excluded | LFM2.5/LFM3 (revenue limit), Qwen2.5 3B (non-commercial), piper-tts and Symja (GPL/LGPL), TrOCR maths model (CC BY-NC) | | | | | |

## Keeping it current
- A model, voice, engine, font, sound or sample asset gets a row here **before** it enters the repository, the app or the model catalogue, with redistribution terms checked against the actual files to be distributed.
- A licence change or new version re-opens the row. `versions.json` bumps trigger a look at this file.
- Before release: every row used in the build has no UNVERIFIED or OPEN item, and the in-app notices screen is generated from this file and `dependencies.md` (Part 11.7).
