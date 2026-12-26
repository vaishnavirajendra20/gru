"""Compares offline speech-to-text models on the recordings from fetch_speech_data.py and make_study_speech.ps1.

Word error rate, and time on this computer as a share of the length of the audio. Run with the models venv:
    python -I tools/eval_speech.py [model ...]
The decoding here is what the app does (greedy), so that its Kotlin form can be checked against it.
"""

import json
import os
import pathlib
import re
import sys
import time

import numpy as np
import onnxruntime as ort
import soundfile as sf
from tokenizers import Tokenizer

REPO = pathlib.Path(__file__).resolve().parent.parent
ROOT = pathlib.Path(os.environ.get("GRU_MODELS", "E:/gru-models")) / "speech"
RATE = 16000
ONES = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen".split()


def mel_filters():
    def to_mel(f):
        return np.where(f < 1000, f * 3 / 200, 15 + np.log(np.maximum(f, 1000) / 1000) * 27 / np.log(6.4))

    def to_hz(m):
        return np.where(m < 15, m * 200 / 3, 1000 * np.exp((m - 15) * np.log(6.4) / 27))

    points = to_hz(np.linspace(0, to_mel(np.float64(RATE / 2)), 82))
    bins = np.linspace(0, RATE / 2, 201)
    filters = np.zeros((80, 201))
    for i in range(80):
        low, mid, high = points[i : i + 3]
        rise = (bins - low) / (mid - low)
        fall = (high - bins) / (high - mid)
        filters[i] = np.maximum(0, np.minimum(rise, fall)) * 2 / (high - low)
    return filters


FILTERS = mel_filters()


def log_mel(audio):
    audio = np.pad(audio[: RATE * 30], (0, max(0, RATE * 30 - len(audio))))
    audio = np.pad(audio, 200, mode="reflect")
    window = np.hanning(401)[:-1]
    frames = np.lib.stride_tricks.sliding_window_view(audio, 400)[::160][:3000]
    power = np.abs(np.fft.rfft(frames * window, axis=1)) ** 2
    mel = np.log10(np.maximum(power @ FILTERS.T, 1e-10))
    mel = np.maximum(mel, mel.max() - 8)
    return ((mel + 4) / 4).T.astype(np.float32)[None]


class Model:
    def __init__(self, name):
        folder = ROOT / "models" / name
        options = ort.SessionOptions()
        options.intra_op_num_threads = 4
        self.encoder = ort.InferenceSession(str(folder / "encoder_model_quantized.onnx"), options)
        self.decoder = ort.InferenceSession(str(folder / "decoder_model_merged_quantized.onnx"), options)
        self.tokens = Tokenizer.from_file(str(folder / "tokenizer.json"))
        self.whisper = name.startswith("whisper")
        self.start, self.end = ([50257, 50362], 50256) if self.whisper else ([1], 2)

    def hear(self, audio):
        if self.whisper:
            states = self.encoder.run(None, {"input_features": log_mel(audio)})[0]
        else:
            states = self.encoder.run(None, {"input_values": audio.astype(np.float32)[None]})[0]
        inputs = {i.name: i for i in self.decoder.get_inputs()}
        past = {}
        for name, i in inputs.items():
            if name.startswith("past_key_values"):
                past[name] = np.zeros((1, i.shape[1], 0, i.shape[3]), np.float32)
        names = [o.name for o in self.decoder.get_outputs()]
        ids, probabilities, fed = [], [], list(self.start)
        # A limit on length stops a model that repeats itself.
        limit = min(200, int(len(audio) / RATE * 8) + 10)
        cached = False
        while len(ids) < limit:
            feed = dict(past, input_ids=np.array([fed], np.int64), encoder_hidden_states=states)
            if "use_cache_branch" in inputs:
                feed["use_cache_branch"] = np.array([cached])
            out = dict(zip(names, self.decoder.run(None, feed)))
            logits = out["logits"][0, -1]
            if self.whisper:
                logits[50257:] = -np.inf
                logits[50256] = out["logits"][0, -1, 50256]
                logits[self.end] = out["logits"][0, -1, self.end]
            token = int(np.argmax(logits))
            if token == self.end:
                break
            shifted = logits - logits[token]
            probabilities.append(float(1 / np.exp(shifted[np.isfinite(shifted)]).sum()))
            ids.append(token)
            for name in past:
                present = out["present." + name[len("past_key_values.") :]]
                # The attention over the audio is worked out once and then handed back unchanged.
                if not (cached and ".encoder." in name):
                    past[name] = present
            cached = True
            fed = [token]
        return self.tokens.decode(ids).strip(), probabilities


def number(match):
    n = int(match.group())
    return ONES[n] if n < len(ONES) else match.group()


def words(text):
    text = text.lower().replace("’", "'")
    text = re.sub(r"\b\d+\b", number, text)
    return re.sub(r"[^a-z0-9' ]+", " ", text).split()


def errors(said, heard):
    row = list(range(len(heard) + 1))
    for i, a in enumerate(said, 1):
        previous, row[0] = row[0], i
        for j, b in enumerate(heard, 1):
            previous, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, previous + (a != b))
    return row[-1]


def clips():
    data = ROOT / "data"
    listed = json.loads((data / "clips.json").read_text(encoding="utf-8"))
    sentences = (REPO / "datasets/speech/v1/study-sentences.txt").read_text(encoding="utf-8").splitlines()
    for file in sorted((data / "study").glob("*.wav")):
        voice, index = file.stem.split("-")
        listed.append({"set": "study", "accent": voice, "file": str(file), "text": sentences[int(index)]})
    return listed


def main(names):
    material = []
    for clip in clips():
        audio, rate = sf.read(clip["file"], dtype="float32", always_2d=True)
        audio = audio.mean(axis=1)
        if rate != RATE:
            where = np.arange(0, len(audio), rate / RATE)
            audio = np.interp(where, np.arange(len(audio)), audio).astype(np.float32)
        material.append((clip, audio[: RATE * 30]))
    results = {}
    for name in names:
        model = Model(name)
        totals = {}
        heard_all = []
        for clip, audio in material:
            start = time.perf_counter()
            heard, probabilities = model.hear(audio)
            took = time.perf_counter() - start
            said = words(clip["text"])
            t = totals.setdefault(clip["set"], [0, 0, 0.0, 0.0, 0])
            t[0] += errors(said, words(heard))
            t[1] += len(said)
            t[2] += took
            t[3] += len(audio) / RATE
            t[4] += 1
            heard_all.append({"file": pathlib.Path(clip["file"]).name, "said": clip["text"], "heard": heard,
                              "sure": round(min(probabilities, default=0), 3)})
        results[name] = {
            s: {"clips": t[4], "wordErrorRate": round(t[0] / t[1], 4), "realTimeFactor": round(t[2] / t[3], 3)}
            for s, t in totals.items()
        }
        print(name, json.dumps(results[name]))
        (ROOT / f"heard-{name}.json").write_text(json.dumps(heard_all, indent=1), encoding="utf-8")
    out = REPO / "docs/eval-results/stage9"
    out.mkdir(parents=True, exist_ok=True)
    (out / "speech.json").write_text(json.dumps(results, indent=1) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main(sys.argv[1:] or ["moonshine-tiny", "moonshine-base", "whisper-tiny.en", "whisper-base.en"])
