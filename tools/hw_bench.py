#!/usr/bin/env python3
"""Compares offline handwriting readers on public handwriting (plan T8.2.2). Only totals are written to the project.

  python -I tools/hw_bench.py text  [reader ...]
  python -I tools/hw_bench.py maths [reader ...]

Needs GRU_MODELS (model files; readers to compare under hw/) and, under GRU_MODELS/hwdata:
  brush/brush.zip                BRUSH, Brown University (non-commercial use only)
  mathwriting/...excerpt/        MathWriting excerpt, Google (CC BY-NC-SA 4.0)
Neither is part of this project. Strokes are drawn as pictures the way the app draws them, black on white.
Figures are from a PC with four threads and say nothing of speed on a tablet.
"""
import io
import json
import os
import pathlib
import pickle
import random
import re
import sys
import time
import xml.etree.ElementTree as ET
import zipfile

import numpy as np
import onnxruntime as ort
from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parents[1]
MODELS = pathlib.Path(os.environ.get("GRU_MODELS") or pathlib.Path.home() / "gru-models")
HW = MODELS / "hw"
DATA = MODELS / "hwdata"
OUT = ROOT / "docs" / "eval-results" / "stage8"
LINES = 150


def session(path):
    options = ort.SessionOptions()
    options.intra_op_num_threads = 4
    return ort.InferenceSession(str(path), options, providers=["CPUExecutionProvider"])


def picture(strokes, height, pen=0.07):
    """Strokes drawn on white, [height] pixels high with a margin; [pen] is the line width as a share of the height."""
    points = np.concatenate(strokes)
    low, high = points.min(0), points.max(0)
    size = np.maximum(high - low, 1)
    scale = 2 * height * 0.8 / size[1]
    width = max(1, round(2 * height * pen))
    margin = height * 0.2
    canvas = Image.new("L", (int(size[0] * scale + 4 * margin), int(2 * height)), 255)
    draw = ImageDraw.Draw(canvas)
    for stroke in strokes:
        line = [((x - low[0]) * scale + 2 * margin, (y - low[1]) * scale + 0.4 * height) for x, y in stroke]
        if len(line) == 1:
            line = line * 2
        draw.line(line, fill=0, width=width, joint="curve")
    return canvas.resize((max(1, canvas.width // 2), height), Image.LANCZOS).convert("RGB")


class OnlyArrays(pickle.Unpickler):
    """A pickle can run code when it is read; this one can build NumPy arrays and nothing else."""

    ALLOWED = {
        (module, name)
        for module in ("numpy.core.multiarray", "numpy._core.multiarray")
        for name in ("_reconstruct", "scalar")
    } | {("numpy", "ndarray"), ("numpy", "dtype")}

    def find_class(self, module, name):
        if (module, name) in self.ALLOWED:
            return super().find_class(module, name)
        raise pickle.UnpicklingError(f"refused {module}.{name}")


def text_cases(seed=8):
    archive = zipfile.ZipFile(DATA / "brush" / "brush.zip")
    writers = {}
    for name in sorted(archive.namelist()):
        parts = name.split("/")
        if len(parts) == 3 and parts[0] == "BRUSH" and parts[2].isdigit():
            writers.setdefault(parts[1], []).append(name)
    chosen = random.Random(seed)
    names = [chosen.choice(writers[w]) for w in chosen.sample(sorted(writers), min(LINES, len(writers)))]
    for name in names:
        sentence, drawing, _ = OnlyArrays(io.BytesIO(archive.read(name))).load()
        ends = np.flatnonzero(drawing[:, 2]) + 1
        strokes = [s for s in np.split(drawing[:, :2], ends) if len(s)]
        yield sentence.strip(), strokes


def maths_cases():
    folder = DATA / "mathwriting" / "mathwriting-2024-excerpt"
    space = "{http://www.w3.org/2003/InkML}"
    for path in sorted(folder.glob("test/*.inkml")) + sorted(folder.glob("valid/*.inkml")):
        ink = ET.parse(path).getroot()
        labels = {a.get("type"): a.text for a in ink.findall(f"{space}annotation")}
        strokes = [
            np.array([[float(v) for v in point.split()[:2]] for point in trace.text.split(",")])
            for trace in ink.findall(f"{space}trace")
        ]
        yield labels.get("normalizedLabel") or labels["label"], strokes


def ctc(best, characters):
    out, last = [], 0
    for c in best:
        if c != last and c != 0:
            out.append(characters.get(int(c), ""))
        last = c
    return "".join(out)


def paddle_characters(folder):
    if folder is None:
        listed = (ROOT / "ai/ocr/src/main/assets/en-ppocrv5-chars.txt").read_text(encoding="utf-8").split("\n")
        listed = [c for c in listed if c]
    else:
        lines = (folder / "inference.yml").read_text(encoding="utf-8").split("\n")
        start = next(i for i, line in enumerate(lines) if line.strip() == "character_dict:") + 1
        listed = []
        for line in lines[start:]:
            if not line.lstrip().startswith("- "):
                break
            c = line.lstrip()[2:]
            if len(c) > 1 and c[0] == c[-1] == "'":
                c = c[1:-1].replace("''", "'")
            elif len(c) > 1 and c[0] == c[-1] == '"':
                c = json.loads(c)
            listed.append(c)
    return {i + 1: c for i, c in enumerate(listed + [" "])}


def paddle(model, folder, pen=0.07):
    run, characters = session(model), paddle_characters(folder)

    def read(strokes):
        image = picture(strokes, 48, pen)
        values = np.asarray(image, np.float32)[:, :, ::-1] / 127.5 - 1
        out = run.run(None, {run.get_inputs()[0].name: values.transpose(2, 0, 1)[None].copy()})[0]
        return ctc(out[0].argmax(-1), characters)

    return read, [model]


def kraken():
    model = HW / "v6htr" / "htr-small-fp32.onnx"
    run = session(model)
    codec = json.loads((HW / "v6htr" / "codec.json").read_text(encoding="utf-8"))["caracteres"]
    characters = {v: k for k, v in codec.items()}

    def read(strokes):
        image = picture(strokes, 96)
        padded = Image.new("RGB", (image.width + 32, 96), "white")
        padded.paste(image, (16, 0))
        values = 1 - np.asarray(padded, np.float32) / 255
        out = run.run(None, {run.get_inputs()[0].name: values.transpose(2, 0, 1)[None].copy()})[0]
        return ctc(out[0].argmax(0), characters)

    return read, [model]


def squashed(image):
    values = np.asarray(image.resize((384, 384), Image.BICUBIC), np.float32) / 127.5 - 1
    return values.transpose(2, 0, 1)


def texteller_view(image):
    """One grey channel, the longer side 448, the rest filled with white."""
    grey = image.convert("L")
    scale = 448 / max(grey.size)
    grey = grey.resize((max(1, round(grey.width * scale)), max(1, round(grey.height * scale))), Image.BICUBIC)
    square = Image.new("L", (448, 448), 255)
    square.paste(grey, (0, 0))
    return ((np.asarray(square, np.float32) / 255 - 0.9545467) / 0.15394445)[None]


def mixtex_view(image):
    values = np.asarray(image.resize((500, 400), Image.BICUBIC), np.float32) / 127.5 - 1
    return values.transpose(2, 0, 1)


def seq2seq(folder, encoder, decoder, height, start, ends, pen=0.07, view=squashed):
    """An encoder over a square picture and a decoder asked for one token at a time."""
    from tokenizers import Tokenizer

    eyes, hand = session(folder / encoder), session(folder / decoder)
    words = Tokenizer.from_file(str(folder / "tokenizer.json"))

    def read(strokes):
        values = view(picture(strokes, height, pen))
        seen = eyes.run(None, {eyes.get_inputs()[0].name: values[None].astype(np.float32)})[0]
        ids = [start]
        while len(ids) < 192:
            logits = hand.run(None, {"input_ids": np.array([ids], np.int64), "encoder_hidden_states": seen})[0]
            ids.append(int(logits[0, -1].argmax()))
            if ids[-1] in ends:
                break
        return words.decode(ids, skip_special_tokens=True)

    return read, [folder / encoder, folder / decoder]


def formulanet():
    from tokenizers import Tokenizer

    folder = HW / "formulanet-s"
    eyes, hand = session(folder / "encoder.onnx"), session(folder / "decoder.onnx")
    words = Tokenizer.from_file(str(folder / "tokenizer.json"))

    def read(strokes):
        image = picture(strokes, 192, 0.05)
        scale = 384 / max(image.size)
        image = image.resize((max(1, round(image.width * scale)), max(1, round(image.height * scale))), Image.BILINEAR)
        square = Image.new("RGB", (384, 384), "black")
        square.paste(image, ((384 - image.width) // 2, (384 - image.height) // 2))
        grey = (np.asarray(square.convert("L"), np.float32) / 255 - 0.7931) / 0.1738
        keys, values = eyes.run(None, {"image": grey[None, None].astype(np.float32)})
        past = np.zeros((2, 1, 16, 0, 24), np.float32)
        past_k, past_v, ids, step = past, past, [0, 0, 0], np.array([[0, 0, 0]], np.int64)
        for _ in range(120):
            logits, past_k, past_v = hand.run(
                None,
                {"input_ids": step, "past_self_k": past_k, "past_self_v": past_v, "cross_k": keys, "cross_v": values},
            )
            following = logits[0, -3:].argmax(-1).astype(np.int64)
            ids.extend(following.tolist())
            if 2 in following:
                ids = ids[: ids.index(2)]
                break
            step = following[None]
        return words.decode(ids, skip_special_tokens=True)

    return read, [folder / "encoder.onnx", folder / "decoder.onnx"]


TEXT = {
    "ppocrv5-mobile": lambda: paddle(MODELS / "ocr" / "en_PP-OCRv5_mobile_rec.onnx", None),
    "ppocrv5-server": lambda: paddle(HW / "v5server" / "inference.onnx", HW / "v5server"),
    "ppocrv6-small": lambda: paddle(HW / "v6small" / "inference.onnx", HW / "v6small"),
    "ppocrv6-medium": lambda: paddle(HW / "v6medium" / "inference.onnx", HW / "v6medium", 0.05),
    "kraken-v6-htr": kraken,
    "trocr-small-int8": lambda: seq2seq(
        HW / "trocr-small", "encoder_model_quantized.onnx", "decoder_model_quantized.onnx", 64, 2, {2}
    ),
    "trocr-small": lambda: seq2seq(HW / "trocr-small", "encoder_model.onnx", "decoder_model.onnx", 64, 2, {2}),
    "trocr-base-int8": lambda: seq2seq(
        HW / "trocr-base", "encoder_model_quantized.onnx", "decoder_model_quantized.onnx", 64, 2, {2}
    ),
}
MATHS = {
    "pix2text-mfr": lambda: seq2seq(MODELS / "math", "encoder_model.onnx", "decoder_model.onnx", 512, 1, {2}, 0.015),
    "texteller3-int8": lambda: seq2seq(
        HW / "texteller", "encoder_model_int8.onnx", "decoder_model_int8.onnx", 384, 2, {2}, 0.018, texteller_view
    ),
    "texteller3": lambda: seq2seq(
        HW / "texteller-fp16", "encoder_model.onnx", "decoder_model.onnx", 384, 2, {2}, 0.018, texteller_view
    ),
    "mixtex": lambda: seq2seq(
        HW / "mixtex", "encoder_model.onnx", "decoder_model.onnx", 256, 0, {2, 25678}, 0.02, mixtex_view
    ),
    "formulanet-plus-s": formulanet,
}


def distance(a, b):
    row = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        previous, row[0] = row[0], i
        for j, y in enumerate(b, 1):
            previous, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, previous + (x != y))
    return row[-1]


def tokens(latex):
    """LaTeX as the symbols it shows: spacing, sizing and braces round one symbol make no difference."""
    latex = latex.replace("\\[", "").replace("\\]", "")
    latex = re.sub(r"\\(left|right|displaystyle|,|;|!|quad)(?![a-zA-Z])", "", latex.replace("\\ ", " "))
    latex = re.sub(r"\\(mathrm|mathit|operatorname\*?|text)(?![a-zA-Z])", "", latex).replace("\\dfrac", "\\frac")
    out = re.findall(r"\\[a-zA-Z]+|\\.|\S", latex)
    changed = True
    while changed:
        changed = False
        for i in range(len(out) - 2):
            if out[i] == "{" and out[i + 2] == "}" and out[i + 1] not in "{}":
                out[i : i + 3] = [out[i + 1]]
                changed = True
                break
    return out


def main():
    kind = sys.argv[1]
    readers = TEXT if kind == "text" else MATHS
    cases = list(text_cases() if kind == "text" else maths_cases())
    OUT.mkdir(parents=True, exist_ok=True)
    path = OUT / f"readers-{kind}.json"
    totals = json.loads(path.read_text()) if path.exists() else {}
    for name in sys.argv[2:] or readers:
        read, files = readers[name]()
        wrong = long = wrong_words = words = exact = lowered = 0
        times = []
        for label, strokes in cases:
            began = time.perf_counter()
            answer = read(strokes).strip()
            times.append(time.perf_counter() - began)
            if kind == "text":
                wrong += distance(answer, label)
                lowered += distance(answer.lower(), label.lower())
                long += len(label)
                wrong_words += distance(answer.split(), label.split())
                words += len(label.split())
                exact += answer == label
            else:
                got, want = tokens(answer), tokens(label)
                wrong += distance(got, want)
                long += len(want)
                exact += got == want
        result = {
            "cases": len(cases),
            "exact": round(exact / len(cases), 3),
            "character_errors" if kind == "text" else "symbol_errors": round(wrong / long, 3),
            "median_ms": round(1000 * float(np.median(times))),
            "p90_ms": round(1000 * float(np.percentile(times, 90))),
            "size_mb": round(sum(f.stat().st_size for f in files) / 1e6, 1),
        }
        if kind == "text":
            result["character_errors_any_case"] = round(lowered / long, 3)
            result["word_errors"] = round(wrong_words / words, 3)
        totals[name] = result
        print(name, json.dumps(result), flush=True)
        path.write_text(json.dumps(totals, indent=1) + "\n")


if __name__ == "__main__":
    main()
