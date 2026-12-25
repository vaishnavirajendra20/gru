#!/usr/bin/env python3
"""The verified-reasoning figures that need the model (Stage 6), run on a device or emulator.

  python tools/eval_verified.py                run the suites, then score
  python tools/eval_verified.py --score-only   score the results already under docs/eval-results/stage6

Fails when a calculation gives a wrong result or one is run for a question that asks for none.
"""
import json
import pathlib
import re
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


NUMBER = re.compile(r"-?\d+(?:\.\d+)?")


def numbers(text):
    return [float(n) for n in NUMBER.findall(re.sub(r"(?<=\d),(?=\d{3})", "", text))]


FRACTION = re.compile(r"\\[dt]?frac\s*\{([^{}]*)\}\s*\{([^{}]*)\}")


def bracketed(part):
    part = part.strip()
    return f"({part})" if re.search(r"\S\s*[-+]", part) else part


def plain(text):
    """Without spacing and the marks of TeX, to look for an expression inside prose."""
    text = FRACTION.sub(lambda m: f"{bracketed(m[1])}/{bracketed(m[2])}", text)
    text = re.sub(r"\\(?:left|right|boxed|text)|[$\\{}*\s]", "", text)
    return text.replace("²", "^2").replace("³", "^3").replace("→", "->").lower()


def holds(case, text):
    """Whether [text] ends at the case's answer. Lenient about wording, so it can only flatter the model."""
    end = text.strip()[-160:]
    if case["kind"] == "word":
        return any(abs(n - case["value"]) <= 0.005 * abs(case["value"]) for n in numbers(end))
    expected = case["expected"]
    if plain(expected) in plain(end):
        return True
    value = expected.split("=", 1)[-1].strip()
    if re.fullmatch(r"-?\d+(?:\.\d+)?(?: [\w/^]+)?", value):
        return numbers(value)[0] in numbers(end)
    return False


def quantities(folder):
    """The model on its own, against what the application calculates for the same question (plan T6.10.2)."""
    cases = {}
    for subject in ("maths", "physics", "chemistry"):
        cases.update({c["id"]: c for c in rows(ROOT / f"datasets/subject-{subject}/v1/cases.jsonl")})
    made = rows(OUT / folder / "quantities.jsonl")
    out = {}
    for kind, name in (("answer", "stated calculations"), ("word", "word problems")):
        of = [r for r in made if cases[r["id"]]["kind"] == kind]
        alone = {r["id"] for r in of if holds(cases[r["id"]], r["text"])}
        shown = [r for r in of if "result" in r]
        right = {r["id"] for r in shown if holds(cases[r["id"]], r["result"])}
        # What the student gets: the calculation where there is one, otherwise the model's words.
        together = right | {i for i in alone if i not in {r["id"] for r in shown}}
        out[f"{name}: model alone right"] = [len(alone), len(of)]
        out[f"{name}: with every calculation shown, right"] = [len(together), len(of)]
        # What the application does: only a calculation its rules read is shown.
        rules = {r["id"] for r in shown if r["fromWords"]}
        shipped = (right & rules) | (alone - rules)
        out[f"{name}: as shipped right"] = [len(shipped), len(of)]
        out[f"{name}: calculation shown"] = [len(shown), len(of)]
        out[f"{name}: calculation shown that misses the answer"] = [len(shown) - len(right), len(shown)]
    held = [r for r in made if r.get("fromWords") and "agreement" in r]
    wrong = [r for r in held if not holds(cases[r["id"]], r["text"])]
    right_words = [r for r in held if holds(cases[r["id"]], r["text"])]
    out["wrong model answers passed as agreeing"] = [sum(r["agreement"] == "AGREES" for r in wrong), len(wrong)]
    out["wrong model answers marked as disagreeing"] = [sum(r["agreement"] == "DISAGREES" for r in wrong), len(wrong)]
    out["right model answers marked as disagreeing"] = [
        sum(r["agreement"] == "DISAGREES" for r in right_words),
        len(right_words),
    ]
    read = [r for r in made if "result" in r and not r["fromWords"]]
    out["calculations read by the model that miss the answer"] = [
        sum(not holds(cases[r["id"]], r["result"]) for r in read),
        len(read),
    ]
    return out


def ladder(folder):
    """Hint-ladder problems whose solution step carries the right calculated answer."""
    path = OUT / folder / "ladder.jsonl"
    if not path.is_file():
        return {}
    cases = {c["id"]: c for c in rows(ROOT / "datasets/seed-tutor/v1/hint-ladder.jsonl")}
    steps = [r for r in rows(path) if r.get("level") == 6 and r.get("checked")]
    right = {r["id"] for r in steps if float(cases[r["id"]]["answer"]) in numbers(r["checked"].split("or")[-1])}
    return {
        "hint ladder: problems given the right calculated answer": [len(right), len(cases)],
        "hint ladder: calculated answers that miss": [len({r["id"] for r in steps} - right), len(steps)],
    }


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
    for folder in ("qwen3-06b", "qwen35-08b"):
        if (OUT / folder / "quantities.jsonl").is_file():
            figures.update({f"{folder}, {name}": v for name, v in quantities(folder).items()})
            for name, (count, of) in quantities(folder).items():
                print(f"{folder}, {name}: {count}/{of}")
    for folder in ("tutor", "tutor-qwen35-08b"):
        for name, (count, of) in ladder(folder).items():
            figures[f"{folder}, {name}"] = [count, of]
            print(f"{folder}, {name}: {count}/{of}")
    (OUT / "verified.json").write_text(json.dumps(figures, indent=2) + "\n", encoding="utf-8", newline="\n")
    # A direct question must never be misread; for the model's readings the student is shown what was calculated.
    bad = figures["direct questions calculated wrong"][0] + figures["calculations run for other questions"][0]
    if bad:
        sys.exit("a calculation was wrong or unasked")


if __name__ == "__main__":
    main()
