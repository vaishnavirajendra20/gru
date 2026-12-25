#!/usr/bin/env python3
"""Makes pages for measuring layout (plan T8.4.3) out of real handwriting lines, outside the project.

  python -I tools/hw_layout_pages.py     writes GRU_MODELS/hwdata/layout-pages.txt

One page per row: the kind of layout, the strokes as "x,y;x,y|...", and the stroke numbers of each expected part in
reading order. `LayoutPagesTest` reads it and writes the figures.
"""
import importlib.util
import pathlib
import random
import sys

import numpy as np

spec = importlib.util.spec_from_file_location("hw_bench", pathlib.Path(__file__).with_name("hw_bench.py"))
bench = importlib.util.module_from_spec(spec)
spec.loader.exec_module(bench)

LINE = 70.0  # the pitch of ruled lines, in sheet units


def placed(strokes, x, y, most):
    """A line scaled so that its letters are about half the pitch high, no wider than [most]."""
    points = np.concatenate(strokes)
    low, size = points.min(0), np.maximum(np.ptp(points, 0), 1)
    scale = min(LINE * 0.65 / size[1], most / size[0])
    return [(s - low) * scale + (x, y) for s in strokes]


def main():
    cases = [strokes for text, strokes in bench.text_cases() if 6 <= len(text) <= 30]
    chosen = random.Random(int(sys.argv[1]) if len(sys.argv) > 1 else 3)
    rows = []
    for number in range(120):
        kind = ["paragraphs", "columns", "side-note"][number % 3]
        parts = []
        if kind == "paragraphs":
            y = 80.0
            for block in (chosen.randint(2, 4), chosen.randint(2, 3)):
                for _ in range(block):
                    parts.append(placed(chosen.choice(cases), 60 + chosen.uniform(-8, 8), y, 800))
                    y += LINE
                y += LINE
        elif kind == "columns":
            for side in (40, 540):
                for row in range(3):
                    parts.append(placed(chosen.choice(cases), side, 80 + row * LINE, 400))
        else:
            for row in range(4):
                parts.append(placed(chosen.choice(cases), 40, 80 + row * LINE, 620))
                if row == 1:
                    parts.append(placed(chosen.choice(cases), 790, 80 + row * LINE, 180))
        strokes, expected = [], []
        for part in parts:
            expected.append(",".join(str(len(strokes) + i) for i in range(len(part))))
            strokes.extend(part)
        drawn = "|".join(";".join(f"{x:.1f},{y:.1f}" for x, y in s) for s in strokes)
        rows.append("\t".join([kind, drawn, "/".join(expected)]))
    (bench.DATA / "layout-pages.txt").write_text("\n".join(rows) + "\n", encoding="utf-8")
    print(f"{len(rows)} pages")


if __name__ == "__main__":
    main()
