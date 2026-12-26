# :ai:speech

**Purpose:** Speech-to-text and text-to-speech providers.

**Public API:** `WhisperRecognitionProvider` (`SpeechRecognitionProvider`, Whisper base.en on ONNX Runtime) and `SystemSpeechProvider` (`SpeechSynthesisProvider`, the device's offline voices).

**Invariants:** Implements core:ai-api only. Audio is never written to a file.

`assets/whisper-en-tokens.json` is the vocabulary of `openai/whisper-base.en` (Apache-2.0).
