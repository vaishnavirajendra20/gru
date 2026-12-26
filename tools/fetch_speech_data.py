"""Fetches the speech models and public test recordings used by eval_speech.py (plan T9.7.1, T9.10.2).

Everything goes to GRU_MODELS/speech, outside the repository. Models are pinned to a revision.
Recordings: LibriSpeech sample (CC BY 4.0) and Common Voice clips with a stated accent (CC0).
"""

import json
import os
import pathlib
import urllib.parse
import urllib.request

ROOT = pathlib.Path(os.environ.get("GRU_MODELS", "E:/gru-models")) / "speech"
MODELS = {
    "moonshine-tiny": ("onnx-community/moonshine-tiny-ONNX", "a6da1241cd305dcd64eab1edbd615f2bb9aabb95"),
    "moonshine-base": ("onnx-community/moonshine-base-ONNX", "b1e9b6aae3c3c7298f10c3798393fdf38e8fbbad"),
    "whisper-tiny.en": ("onnx-community/whisper-tiny.en", "794207fec2761281fe63a23a94b7e9f53a4efbc1"),
    "whisper-base.en": ("onnx-community/whisper-base.en", "51eefc0af78b103839eda9e7e4f4186acc6517fe"),
}
FILES = ["onnx/encoder_model_quantized.onnx", "onnx/decoder_model_merged_quantized.onnx", "tokenizer.json"]
ROWS = "https://datasets-server.huggingface.co/rows?"
EACH_ACCENT = 12


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "speech-eval"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def save(url, path):
    if path.exists():
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    data = get(url)
    path.write_bytes(data)
    print(f"{len(data):>10}  {path.relative_to(ROOT)}")


def rows(dataset, config, split, offset):
    query = urllib.parse.urlencode(
        {"dataset": dataset, "config": config, "split": split, "offset": offset, "length": 100}
    )
    return json.loads(get(ROWS + query))["rows"]


def main():
    for name, (repo, revision) in MODELS.items():
        for file in FILES:
            url = f"https://huggingface.co/{repo}/resolve/{revision}/{file}"
            save(url, ROOT / "models" / name / pathlib.Path(file).name)

    clips = []
    for index, item in enumerate(rows("hf-internal-testing/librispeech_asr_dummy", "clean", "validation", 0)):
        row = item["row"]
        path = ROOT / "data" / "librispeech" / f"{index:03}.wav"
        save(row["audio"][0]["src"], path)
        clips.append({"set": "librispeech", "accent": "us-read", "file": str(path), "text": row["text"]})

    taken = {}
    for offset in (0, 100, 200, 300):
        for item in rows("DTU54DL/common-accent", "default", "test", offset):
            row = item["row"]
            accent = row["accent"]
            if taken.get(accent, 0) >= EACH_ACCENT:
                continue
            taken[accent] = taken.get(accent, 0) + 1
            path = ROOT / "data" / "accented" / f"{item['row_idx']:04}.mp3"
            save(row["audio"][0]["src"], path)
            clips.append({"set": "accented", "accent": accent, "file": str(path), "text": row["sentence"]})

    (ROOT / "data" / "clips.json").write_text(json.dumps(clips, indent=1), encoding="utf-8")
    print(len(clips), "clips;", taken)


if __name__ == "__main__":
    main()
