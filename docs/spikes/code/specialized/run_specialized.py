"""Part 1.7: host tests for embeddings, reranker, sqlite-vec, OCR and speech-to-text. HOST-ONLY.

Run with the isolated environment: E:/gru-models/venv/Scripts/python run_specialized.py <retrieval|vec|ocr|stt>
Models are read from E:/gru-models/special (see docs/models/downloads-specialized.json); they are not in git.
"""
import io, json, math, pathlib, random, re, sqlite3, subprocess, sys, tempfile, time
from collections import Counter

import numpy as np

ROOT = pathlib.Path(__file__).resolve().parents[4]
MODELS = pathlib.Path("E:/gru-models/special")
OUT = ROOT / "docs" / "models" / "results-specialized"
THREADS = 4


def lines(path):
    return [json.loads(x) for x in (ROOT / "datasets" / path).read_text(encoding="utf-8").splitlines() if x.strip()]


def save(name, data):
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.json").write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")
    print(json.dumps(data, indent=1))


class Onnx:
    def __init__(self, folder, file):
        import onnxruntime as ort
        from tokenizers import Tokenizer
        opts = ort.SessionOptions()
        opts.intra_op_num_threads = THREADS
        self.session = ort.InferenceSession(str(MODELS / folder / file), opts, providers=["CPUExecutionProvider"])
        self.tok = Tokenizer.from_file(str(MODELS / folder / "tokenizer.json"))
        self.tok.no_padding() if hasattr(self.tok, "no_padding") else None
        self.tok.enable_truncation(512)
        self.size = (MODELS / folder / file).stat().st_size

    def run(self, *text):
        e = self.tok.encode(*text)
        feed = {"input_ids": e.ids, "attention_mask": e.attention_mask, "token_type_ids": e.type_ids}
        feed = {i.name: np.array([feed[i.name]], dtype=np.int64) for i in self.session.get_inputs()}
        return self.session.run(None, feed)[0], np.array(e.attention_mask)


def embedder(folder, file, pooling, query_prefix="", passage_prefix=""):
    m = Onnx(folder, file)

    def embed(text, query=False):
        out, mask = m.run((query_prefix if query else passage_prefix) + text)
        v = out[0, 0] if pooling == "cls" else (out[0] * mask[:, None]).sum(0) / mask.sum()
        return v / np.linalg.norm(v)

    return m, embed


def words(text):
    return re.findall(r"[a-z0-9]+", text.lower())


def bm25(passages):
    docs = [Counter(words(p)) for p in passages]
    avg = sum(sum(d.values()) for d in docs) / len(docs)
    df = Counter(w for d in docs for w in d)

    def score(q):
        out = np.zeros(len(docs))
        for i, d in enumerate(docs):
            for w in set(words(q)):
                if d[w]:
                    idf = math.log(1 + (len(docs) - df[w] + 0.5) / (df[w] + 0.5))
                    out[i] += idf * d[w] * 2.2 / (d[w] + 1.2 * (0.25 + 0.75 * sum(d.values()) / avg))
        return out

    return score


def metrics(questions, ids, scorer):
    ranks, times, top = [], [], {True: [], False: []}
    for q in questions:
        start = time.perf_counter()
        scores = scorer(q["question"])
        times.append((time.perf_counter() - start) * 1000)
        order = np.argsort(-scores, kind="stable")
        top[bool(q["mustAbstain"])].append(float(scores[order[0]]))
        if not q["mustAbstain"]:
            gold = set(q["expectedPassageIds"])
            ranks.append(next((r + 1 for r, i in enumerate(order) if ids[i] in gold), 10**6))
    # Best threshold on the top score for "answer or abstain", fitted on this same set, so optimistic.
    best = max((0.5 * (np.mean([s >= t for s in top[False]]) + np.mean([s < t for s in top[True]])), t)
               for t in top[False] + top[True])
    n = len(ranks)
    return {"recall@1": sum(r <= 1 for r in ranks) / n, "recall@5": sum(r <= 5 for r in ranks) / n,
            "mrr": round(sum(1 / r for r in ranks) / n, 4), "abstainBalancedAccuracy": round(float(best[0]), 3),
            "medianQueryMs": round(float(np.median(times)), 2)}


def retrieval():
    rows = lines("seed-docs/v1/passages.jsonl")
    ids, passages = [p["id"] for p in rows], [p["text"] for p in rows]
    questions = lines("seed-retrieval/v1/questions.jsonl")
    lex = bm25(passages)
    result = {"environment": "HOST-ONLY, CPU, 4 threads", "passages": len(ids), "questions": len(questions), "systems": {}}
    result["systems"]["bm25"] = metrics(questions, ids, lex)
    specs = {
        "all-MiniLM-L6-v2 int8": ("all-MiniLM-L6-v2", "model_qint8_avx512.onnx", "mean"),
        "bge-small-en-v1.5 fp32": ("bge-small-en-v1.5", "model.onnx", "cls",
                                   "Represent this sentence for searching relevant passages: "),
        "e5-small-v2 int8": ("e5-small-v2", "model_qint8_avx512_vnni.onnx", "mean", "query: ", "passage: "),
    }
    reranker = Onnx("ms-marco-MiniLM-L6-v2", "model_qint8_avx512.onnx")
    for name, spec in specs.items():
        model, embed = embedder(*spec)
        start = time.perf_counter()
        matrix = np.stack([embed(p) for p in passages])
        per_passage = (time.perf_counter() - start) * 1000 / len(passages)

        def dense(q):
            return matrix @ embed(q, query=True)

        def hybrid(q):  # reciprocal rank fusion of the lexical and dense rankings
            fused = np.zeros(len(ids))
            for scores in (lex(q), dense(q)):
                for rank, i in enumerate(np.argsort(-scores, kind="stable")):
                    fused[i] += 1 / (60 + rank + 1)
            return fused

        def reranked(q):
            first = hybrid(q)
            out = np.full(len(ids), -1e9)
            for i in np.argsort(-first, kind="stable")[:20]:
                out[i] = float(reranker.run(q, passages[i])[0][0, 0])
            return out

        result["systems"][name] = {**metrics(questions, ids, dense), "modelBytes": model.size,
                                   "dimensions": int(matrix.shape[1]), "msPerPassage": round(per_passage, 2)}
        result["systems"][f"{name} + bm25"] = metrics(questions, ids, hybrid)
        result["systems"][f"{name} + bm25 + reranker"] = {**metrics(questions, ids, reranked), "rerankerBytes": reranker.size}
    save("retrieval", result)


def vec():
    import sqlite_vec
    out = {"environment": "HOST-ONLY, sqlite-vec " + sqlite_vec.__version__ if hasattr(sqlite_vec, "__version__") else "HOST-ONLY",
           "dimensions": 384, "rows": []}
    rng = np.random.default_rng(1)
    for n in (10_000, 100_000):
        db = sqlite3.connect(":memory:")
        db.enable_load_extension(True)
        sqlite_vec.load(db)
        db.execute("create virtual table v using vec0(e float[384])")
        data = rng.standard_normal((n, 384)).astype(np.float32)
        data /= np.linalg.norm(data, axis=1, keepdims=True)
        start = time.perf_counter()
        db.executemany("insert into v(rowid, e) values (?, ?)", ((i, data[i].tobytes()) for i in range(n)))
        insert = time.perf_counter() - start
        times = []
        for k in range(30):
            q = data[int(rng.integers(n))].tobytes()
            start = time.perf_counter()
            db.execute("select rowid from v where e match ? and k = 10", (q,)).fetchall()
            times.append((time.perf_counter() - start) * 1000)
        out["rows"].append({"vectors": n, "p50ms": round(float(np.median(times)), 2),
                            "p95ms": round(float(np.percentile(times, 95)), 2), "insertSeconds": round(insert, 1)})
    save("sqlite-vec", out)


def distance(a, b):
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[-1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


def ocr():
    """Synthetic pages rendered from the seed passages; not real scans (those need HG-0-4-1)."""
    from PIL import Image, ImageDraw, ImageFont, ImageFilter
    from rapidocr_onnxruntime import RapidOCR
    engine = RapidOCR()
    rows = lines("seed-docs/v1/passages.jsonl")[::5]
    fonts = ["C:/Windows/Fonts/times.ttf", "C:/Windows/Fonts/arial.ttf"]

    def page(text, font):
        f = ImageFont.truetype(font, 25)  # about 12 pt at 150 dpi
        img = Image.new("L", (1240, 600), 255)
        d, line, y = ImageDraw.Draw(img), "", 60
        for w in text.split():
            if d.textlength(f"{line} {w}", font=f) > 1100:
                d.text((70, y), line, font=f, fill=0)
                line, y = w, y + 40
            else:
                line = f"{line} {w}".strip()
        d.text((70, y), line, font=f, fill=0)
        return img.crop((0, 0, 1240, y + 100))

    def degrade(img, rng):
        w, h = img.size
        img = img.rotate(rng.uniform(-2, 2), expand=True, fillcolor=255).resize((int(w * 0.67), int(h * 0.67)))
        img = img.filter(ImageFilter.GaussianBlur(0.8))
        noise = np.random.default_rng(rng.randrange(1 << 30)).normal(0, 18, (img.size[1], img.size[0]))
        img = Image.fromarray(np.clip(np.array(img) * 0.85 + 20 + noise, 0, 255).astype(np.uint8))
        buf = io.BytesIO()
        img.save(buf, "JPEG", quality=45)
        return Image.open(buf)

    out = {"environment": "HOST-ONLY, rapidocr-onnxruntime (PaddleOCR models)", "pages": len(rows), "variants": {}}
    for variant in ("clean 150 dpi", "degraded 100 dpi"):
        rng = random.Random(7)
        ce = cn = we = wn = 0
        secs, sample = [], None
        for n, p in enumerate(rows):
            img = page(p["text"], fonts[n % 2])
            if variant.startswith("degraded"):
                img = degrade(img, rng)
            start = time.perf_counter()
            found, _ = engine(np.array(img.convert("RGB")))
            secs.append(time.perf_counter() - start)
            got = " ".join(r[1] for r in found or [])
            want = " ".join(p["text"].split())
            # Spacing is scored by the word error rate only, so the character rate ignores it.
            a, b = got.replace(" ", ""), want.replace(" ", "")
            ce, cn = ce + distance(a, b), cn + len(b)
            we, wn = we + distance(got.lower().split(), want.lower().split()), wn + len(want.split())
            sample = sample or {"expected": want[:160], "got": got[:160]}
        out["variants"][variant] = {"charErrorRate": round(ce / cn, 4), "wordErrorRate": round(we / wn, 4),
                                    "medianSecondsPerPage": round(float(np.median(secs)), 2), "sample": sample}
    save("ocr", out)


def stt():
    """Questions read by Windows voices: synthetic speech, not students."""
    import wave
    from pywhispercpp.model import Model
    questions = [q["question"] for q in lines("seed-retrieval/v1/questions.jsonl")][::4]
    with tempfile.TemporaryDirectory() as tmp:
        tmp = pathlib.Path(tmp)
        (tmp / "q.txt").write_text("\n".join(questions), encoding="utf-8")
        script = ("Add-Type -AssemblyName System.Speech; $s = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
                  "$f = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000, 'Sixteen', 'Mono'); $i = 0; "
                  f"foreach ($t in Get-Content -Encoding UTF8 '{tmp}/q.txt') {{ "
                  "$s.SelectVoice($(if ($i % 2) {'Microsoft Zira Desktop'} else {'Microsoft David Desktop'})); "
                  f"$s.SetOutputToWaveFile(\"{tmp}/$i.wav\", $f); $s.Speak($t); $s.SetOutputToNull(); $i++ }}")
        subprocess.run(["powershell", "-NoProfile", "-Command", script], check=True)
        out = {"environment": "HOST-ONLY, CPU, 4 threads, synthetic Windows voices", "clips": len(questions), "models": {}}
        for file in ("ggml-tiny.en.bin", "ggml-base.en-q5_1.bin"):
            model = Model(str(MODELS / "whisper.cpp" / file), n_threads=THREADS, print_progress=False,
                          print_realtime=False, redirect_whispercpp_logs_to=None)
            errors = total = 0
            audio = spent = 0.0
            samples = []
            for i, want in enumerate(questions):
                with wave.open(str(tmp / f"{i}.wav")) as w:
                    pcm = np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(np.float32) / 32768
                audio += len(pcm) / 16000
                start = time.perf_counter()
                got = " ".join(s.text for s in model.transcribe(pcm))
                spent += time.perf_counter() - start
                errors, total = errors + distance(words(got), words(want)), total + len(words(want))
                if words(got) != words(want) and len(samples) < 5:
                    samples.append({"expected": want, "got": got.strip()})
            out["models"][file] = {"wordErrorRate": round(errors / total, 4), "audioSeconds": round(audio, 1),
                                   "realTimeFactor": round(spent / audio, 3),
                                   "bytes": (MODELS / "whisper.cpp" / file).stat().st_size, "samples": samples}
    save("stt", out)


{"retrieval": retrieval, "vec": vec, "ocr": ocr, "stt": stt}[sys.argv[1]]()
