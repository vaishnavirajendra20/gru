#!/usr/bin/env python3
"""The owner's marking sheet for Stage 7, and the comparison with the app's marks once it is filled in.

  python tools/owner_marking.py sheet   # writes docs/eval-results/stage7/OWNER_MARKING_SHEET.csv
  python tools/owner_marking.py score   # reads the filled sheet and prints the agreement

The sheet shows no marks, so that whoever fills it in is not led. Nothing here counts as reviewed until it is filled in.
"""
import csv
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "eval-results" / "stage7"
SHEET = OUT / "OWNER_MARKING_SHEET.csv"


def lines(path):
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


def cases():
    return lines(ROOT / "datasets" / "grading" / "v1" / "answers.jsonl")


def sheet():
    if SHEET.exists():
        sys.exit(f"{SHEET} is already there; it is not overwritten")
    with SHEET.open("w", encoding="utf-8-sig", newline="") as f:
        out = csv.writer(f)
        out.writerow(["id", "question", "points (marks)", "out of", "answer", "your marks"])
        for case in cases():
            points = case["rubric"]["points"]
            listed = "; ".join(f"{p['text']} ({p['marks']})" for p in points)
            total = sum(p["marks"] for p in points)
            out.writerow([case["id"], case["question"]["text"], listed, total, case["studentAnswer"], ""])
    print(f"wrote {SHEET}")


def score():
    app = {r["id"]: r for r in lines(OUT / "grading.jsonl") if r["run"] == 0}
    with SHEET.open(encoding="utf-8-sig", newline="") as f:
        rows = [r for r in csv.DictReader(f) if r["your marks"].strip()]
    if not rows:
        sys.exit("no marks filled in yet")
    exact = off = marks = false_full = not_full = 0
    for row in rows:
        yours, result = int(row["your marks"]), app[row["id"]]
        exact += yours == result["marks"]
        off += abs(yours - result["marks"])
        marks += result["outOf"]
        not_full += yours < result["outOf"]
        false_full += yours < result["outOf"] and result["marks"] == result["outOf"]
    print(f"answers marked by you: {len(rows)}")
    print(f"same total mark: {exact}/{len(rows)} ({exact / len(rows):.0%})")
    print(f"mark-by-mark agreement: {1 - off / marks:.0%}")
    print(f"full marks on answers you did not give full marks: {false_full}/{not_full}")


if __name__ == "__main__":
    {"sheet": sheet, "score": score}[sys.argv[1] if len(sys.argv) > 1 else "sheet"]()
