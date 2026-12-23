#!/usr/bin/env python3
"""Says whether the evaluation baseline still describes the code (plan T3.10.3).

  --check   exit 1 when the parser, chunker, embedder, retriever, prompt, versions or gold sets changed since the
            baseline was recorded
  --write   record the current fingerprint; done by tools/eval_full.py after a run that passed
"""
import hashlib
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
STORED = ROOT / "docs" / "eval-results" / "baseline" / "suite-fingerprint.json"

PARTS = {
    "parser and chunker": ["core/ingestion/src/main"],
    "embedder": ["ai/embedding/src/main"],
    "retriever": ["core/retrieval/src/main", "core/database/src/main"],
    "answering": ["core/reliability/src/main"],
    "versions": ["versions.json"],
    "measurement": ["tools/eval/src/main", "benchmark/src/androidTest/kotlin/com/gru/app/benchmark/EvaluationSuiteTest.kt"],
    "gold sets": ["datasets/seed-docs", "datasets/seed-retrieval", "datasets/seed-library", "datasets/seed-grounded"],
}


def fingerprint(paths):
    digest = hashlib.sha256()
    for top in paths:
        path = ROOT / top
        files = [path] if path.is_file() else sorted(p for p in path.rglob("*") if p.is_file())
        for file in files:
            data = file.read_bytes()
            # A checkout may change line endings; that is no change to the code.
            if file.suffix not in (".docx", ".pptx", ".pdf"):
                data = data.replace(b"\r\n", b"\n")
            digest.update(file.relative_to(ROOT).as_posix().encode() + b"\0" + data + b"\0")
    return digest.hexdigest()


def main(mode):
    now = {name: fingerprint(paths) for name, paths in PARTS.items()}
    if mode == "--write":
        STORED.write_text(json.dumps(now, indent=2) + "\n", encoding="utf-8", newline="\n")
        print("fingerprint recorded")
        return 0
    before = json.loads(STORED.read_text(encoding="utf-8")) if STORED.is_file() else {}
    changed = [name for name in now if before.get(name) != now[name]]
    if changed:
        print("Evaluation baseline is out of date; changed: " + ", ".join(changed))
        return 1
    print("Evaluation baseline matches the code")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "--check"))
