#!/usr/bin/env python3
"""Figures from a tutor run (tools/eval_tutor.py), judged against the passage each case is about.

  python tools/score_tutor.py explain
"""
import json
import pathlib
import re
import statistics
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
TOKEN = re.compile(r"\d+(?:[.,]\d+)*|[^\W\d_]+")


def rows(path):
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


def words(text):
    return TOKEN.findall(text.lower())


def ladder():
    """Hints that gave the answer away before the solution, and whether the solutions shown reach it."""
    cases = {c["id"]: c for c in rows(ROOT / "datasets/seed-tutor/v1/hint-ladder.jsonl")}
    steps = rows(ROOT / "docs/eval-results/stage5/ladder.jsonl")
    hints = [r for r in steps if r.get("level", 6) < 6]
    solutions = [r for r in steps if r.get("level") == 6]
    def says(r):
        return re.search(rf"(?:[a-z]\s*=|\bis)\s*{re.escape(cases[r['id']]['answer'])}(?![\d.])", r["text"])
    print(f"hints below the solution {len(hints)}, giving the answer {sum(bool(says(r)) for r in hints)};"
          f" problems {len(cases)}, solution shown {len(solutions)}, reaching the answer {sum(bool(says(r)) for r in solutions)}")


def misconception():
    """How often a right statement is called wrong, and how many wrong ones are found."""
    cases = {c["id"]: c for c in rows(ROOT / "datasets/seed-tutor/v1/misconception.jsonl")}
    made = rows(ROOT / "docs/eval-results/stage5/misconception.jsonl")
    for correct in (True, False):
        group = [r for r in made if (cases[r["id"]]["label"] == "correct") == correct]
        count = lambda outcome: sum(r["outcome"] == outcome for r in group)
        line = (f"{'right' if correct else 'wrong'} statements {len(group)}: stated wrong {count('Found')},"
                f" asked back {count('Unsure')}, nothing wrong {count('NothingWrong')}")
        if not correct:
            line += f", kind right {sum(r.get('type') == cases[r['id']]['label'] for r in group)}"
        print(line)


def main():
    if sys.argv[1:] == ["misconception"]:
        return misconception()
    if sys.argv[1:] == ["ladder"]:
        return ladder()
    sys.stdout.reconfigure(encoding="utf-8")
    suite = sys.argv[1]
    cases = {case["id"]: case for case in rows(ROOT / f"datasets/seed-tutor/v1/{suite}.jsonl")}
    passages = {p["id"]: p["text"] for p in rows(ROOT / "datasets/seed-docs/v1/passages.jsonl")}
    groups = {}
    for result in rows(ROOT / f"docs/eval-results/stage5/{suite}.jsonl"):
        case = cases[result["id"]]
        groups.setdefault(case.get("depth") or case["action"], []).append((case, result))
    for name, group in sorted(groups.items()):
        answered = [(c, r) for c, r in group if r["outcome"] == "Answered"]
        line = f"{name}: answered {len(answered)}/{len(group)}"
        if answered:
            shared, numbers, lengths = [], [], []
            for case, result in answered:
                source = set(words(passages[case["passageId"]]))
                said = [w for w in words(result["text"]) if len(w) >= 4 or w.isdigit()]
                shared.append(sum(w in source for w in said) / max(1, len(said)))
                numbers.append(all(w in source for w in words(result["text"]) if w.isdigit()))
                sentences = [s for s in re.split(r"(?<=[.!?])\s+", result["text"]) if s]
                lengths.append(len(words(result["text"])) / len(sentences))
            line += (f", words shared with the passage {statistics.mean(shared):.2f},"
                     f" no number of its own {sum(numbers)}/{len(numbers)},"
                     f" words a sentence {statistics.mean(lengths):.1f},"
                     f" median {statistics.median(r['ms'] for _, r in answered) / 1000:.1f} s")
        if "mustKeep" in group[0][0] and answered:
            kept = [all(k.lower() in r["text"].lower() for k in c["mustKeep"]) for c, r in answered]
            ratio = [len(r["text"]) / len(passages[c["passageId"]]) for c, r in answered]
            literal = sum(r.get("literal", False) for _, r in answered)
            line += (f", every must-keep fact kept {sum(kept)}/{len(kept)}, the file's own sentences {literal},"
                     f" length against the source {statistics.mean(ratio):.2f}")
        print(line)


if __name__ == "__main__":
    main()
