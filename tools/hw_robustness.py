#!/usr/bin/env python3
"""The chosen readers on harder writing (plan T8.10.1): shaky, slanted, and sparse as fast strokes are.

  python -I tools/hw_robustness.py

The same public samples as `hw_bench.py`, changed by rule. These stand in for other writing styles and are not them.
"""
import importlib.util
import json
import pathlib

import numpy as np

spec = importlib.util.spec_from_file_location("hw_bench", pathlib.Path(__file__).resolve().parent / "hw_bench.py")
bench = importlib.util.module_from_spec(spec)
spec.loader.exec_module(bench)


def height(strokes):
    ys = [y for s in strokes for _, y in s]
    return max(ys) - min(ys) or 1.0


def jittery(strokes, random):
    """Every point moved on its own: a far rougher line than a hand makes."""
    spread = 0.015 * height(strokes)
    return [[(x + random.normal(0, spread), y + random.normal(0, spread)) for x, y in s] for s in strokes]


def wobbly(strokes, random):
    """The line drifts from side to side, as an unsteady hand's does."""
    spread = 0.015 * height(strokes)
    out = []
    for stroke in strokes:
        noise = random.normal(0, spread * 3, (len(stroke) + 8, 2))
        smooth = [np.convolve(noise[:, axis], np.ones(9) / 9, "valid") for axis in (0, 1)]
        out.append([(x + smooth[0][i], y + smooth[1][i]) for i, (x, y) in enumerate(stroke)])
    return out


def slanted(strokes, _):
    bottom = max(y for s in strokes for _, y in s)
    return [[(x + 0.3 * (bottom - y), y) for x, y in s] for s in strokes]


def sparse(strokes, _):
    """Every third point, and the last, as a pen moved fast is sampled."""
    return [list(s[::3]) + ([s[-1]] if (len(s) - 1) % 3 else []) for s in strokes]


CHANGES = {"as written": lambda s, _: s, "wobbly": wobbly, "jittery line": jittery, "slanted": slanted, "fast (sparse points)": sparse}


def main():
    totals = {}
    for kind, name, cases in (
        ("words", "ppocrv6-medium", list(bench.text_cases())),
        ("maths", "texteller3-int8", list(bench.maths_cases())[:60]),
    ):
        read, _ = (bench.TEXT if kind == "words" else bench.MATHS)[name]()
        for change, apply in CHANGES.items():
            random = np.random.default_rng(5)
            wrong = long = exact = 0
            for label, strokes in cases:
                answer = read(apply(strokes, random)).strip()
                got, want = (answer, label) if kind == "words" else (bench.tokens(answer), bench.tokens(label))
                wrong += bench.distance(got, want)
                long += len(want)
                exact += got == want
            result = {"cases": len(cases), "exact": round(exact / len(cases), 3), "errors": round(wrong / long, 3)}
            totals.setdefault(kind, {})[change] = result
            print(kind, change, json.dumps(result), flush=True)
    (bench.OUT / "robustness.json").write_text(json.dumps(totals, indent=1) + "\n")


if __name__ == "__main__":
    main()
