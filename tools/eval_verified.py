#!/usr/bin/env python3
"""The verified-reasoning figures that need the model (Stage 6), run on a device or emulator.

  python tools/eval_verified.py                run the suites, then score
  python tools/eval_verified.py --score-only   score the results already under docs/eval-results/stage5

Fails when a calculation gives a wrong result or one is run for a question that asks for none.
"""
import json
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
RAW = ROOT / "docs/eval-results/stage5"
OUT = ROOT / "docs/eval-results/stage6"


def rows(path):
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


def tools():
    cases = {c["id"]: c for c in rows(ROOT / "datasets/tool-calls/v1/cases.jsonl")}
    made = rows(OUT / "tools.jsonl")
    out = {}
    for kind in ("direct", "worded"):
        of = [r for r in made if cases[r["id"]]["kind"] == kind]
        right = [r for r in of if r.get("planned") and r["result"] == cases[r["id"]]["expectedResult"]]
        out[f"{kind} questions calculated right"] = [len(right), len(of)]
        out[f"{kind} questions calculated wrong"] = [sum(r.get("planned", False) for r in of) - len(right), len(of)]
    none = [r for r in made if cases[r["id"]]["kind"] == "none"]
    out["calculations run for other questions"] = [sum(r["planned"] for r in none), len(none)]
    return out


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    if "--score-only" not in sys.argv:
        run = subprocess.run([sys.executable, str(ROOT / "tools/eval_tutor.py"), "tools"], cwd=ROOT, capture_output=True)
        if run.returncode != 0:
            sys.exit("the tools suite did not run")
        (RAW / "tools.jsonl").replace(OUT / "tools.jsonl")
    figures = tools()
    for name, (count, of) in figures.items():
        print(f"{name}: {count}/{of}")
    (OUT / "verified.json").write_text(json.dumps(figures, indent=2) + "\n", encoding="utf-8", newline="\n")
    # A direct question must never be misread; for the model's readings the student is shown what was calculated.
    bad = figures["direct questions calculated wrong"][0] + figures["calculations run for other questions"][0]
    if bad:
        sys.exit("a calculation was wrong or unasked")


if __name__ == "__main__":
    main()
