"""Puts the models and some recordings on a connected device for SpeechReadingTest, with what eval_speech.py heard.

Run after eval_speech.py:  python -I tools/push_speech_check.py <path to adb>
"""

import json
import os
import pathlib
import subprocess
import sys
import tempfile

import numpy as np
import soundfile as sf

ROOT = pathlib.Path(os.environ.get("GRU_MODELS", "E:/gru-models")) / "speech"
THERE = "/data/local/tmp/gru-speech"
EACH = 10


def main(adb):
    heard = {h["file"]: h["heard"] for h in json.loads((ROOT / "heard-whisper-base.en.json").read_text("utf-8"))}
    data = ROOT / "data"
    files = sorted((data / "study").glob("*.wav"))[::6][:EACH]
    files += sorted((data / "librispeech").glob("*.wav"))[:EACH]
    files += sorted((data / "accented").glob("*.mp3"))[::9][:EACH]
    models = ROOT / "models" / "whisper-base.en"

    def push(source, name):
        subprocess.run([adb, "push", str(source), f"{THERE}/{name}"], check=True, capture_output=True)

    push(models / "encoder_model_quantized.onnx", "encoder.onnx")
    push(models / "decoder_model_merged_quantized.onnx", "decoder.onnx")
    lines = []
    with tempfile.TemporaryDirectory() as made:
        for file in files:
            audio, rate = sf.read(file, dtype="float32", always_2d=True)
            audio = audio.mean(axis=1)
            if rate != 16000:
                audio = np.interp(np.arange(0, len(audio), rate / 16000), np.arange(len(audio)), audio)
            name = file.stem + ".wav"
            sf.write(pathlib.Path(made) / name, audio[: 16000 * 30], 16000, subtype="PCM_16")
            push(pathlib.Path(made) / name, name)
            lines.append(f"{name}\t{heard[file.name]}")
        expected = pathlib.Path(made) / "expected.tsv"
        expected.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
        push(expected, "expected.tsv")
    print(len(lines), "recordings pushed")


if __name__ == "__main__":
    main(sys.argv[1])
