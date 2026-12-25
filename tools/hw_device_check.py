#!/usr/bin/env python3
"""Runs the two handwriting readers inside the app on a device and scores them like `hw_bench.py` does (plan T8.10.1).

  python -I tools/hw_device_check.py words|maths [cases]

A device or emulator has to be running. The samples are public handwriting from GRU_MODELS/hwdata (see hw_bench.py);
they are removed from the device afterwards, and only totals are written to the project.
"""
import importlib.util
import json
import os
import pathlib
import subprocess
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("hw_bench", HERE / "hw_bench.py")
bench = importlib.util.module_from_spec(spec)
spec.loader.exec_module(bench)

ROOT = HERE.parent
ADB = os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk", "platform-tools", "adb.exe")
ADB = ADB if os.path.exists(ADB) else "adb"
GRADLE = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))
TMP = "/data/local/tmp/gru-hw-"
KINDS = {
    "words": (":ai:ink", "com.gru.app.ai.ink.HandwritingReadingTest", {"words.onnx": "v6medium/inference.onnx"}),
    "maths": (
        ":ai:math",
        "com.gru.app.ai.math.HandwrittenMathsTest",
        {"maths-encoder.onnx": "texteller/encoder_model_int8.onnx", "maths-decoder.onnx": "texteller/decoder_model_int8.onnx"},
    ),
}


def adb(*args):
    return subprocess.run([ADB, *args], capture_output=True, text=True, encoding="utf-8", check=False).stdout


def main():
    kind = sys.argv[1]
    module, test, models = KINDS[kind]
    cases = list(bench.text_cases() if kind == "words" else bench.maths_cases())
    cases = cases[: int(sys.argv[2])] if len(sys.argv) > 2 else cases
    rows = ["|".join(";".join(f"{x:.2f},{y:.2f}" for x, y in s) for s in strokes) for _, strokes in cases]
    local = bench.DATA / f"device-{kind}.txt"
    local.write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
    pushed = {f"{kind}.txt": local, **{name: bench.HW / path for name, path in models.items()}}
    for name, path in pushed.items():
        adb("push", str(path), TMP + name)
        adb("shell", "chmod", "644", TMP + name)
    try:
        adb("logcat", "-G", "16M")
        adb("logcat", "-c")
        run = subprocess.run(
            [GRADLE, f"{module}:connectedDebugAndroidTest", f"-Pandroid.testInstrumentationRunnerArguments.class={test}", "-q"],
            cwd=ROOT,
        )
        read = {}
        for line in adb("logcat", "-d", "-s", "HwRead:I").splitlines():
            parts = line.split("HwRead  : ", 1)[-1].split("\t")
            if len(parts) == 4 and parts[0].split()[-1].isdigit():
                read[int(parts[0].split()[-1])] = (int(parts[1]), parts[3], parts[2] == "1")
    finally:
        for name in pushed:
            adb("shell", "rm", "-f", TMP + name)
    if run.returncode != 0 or len(read) != len(cases):
        sys.exit(f"the run failed: {len(read)} of {len(cases)} read")
    wrong = long = exact = 0
    flagged = {True: [0, 0], False: [0, 0]}
    for number, (label, _) in enumerate(cases):
        answer = read[number][1].strip()
        got, want = (answer, label) if kind == "words" else (bench.tokens(answer), bench.tokens(label))
        wrong += bench.distance(got, want)
        long += len(want)
        exact += got == want
        flagged[got == want][0] += read[number][2]
        flagged[got == want][1] += 1
    times = [ms for ms, _, _ in read.values()]
    result = {
        "cases": len(cases),
        "exact": round(exact / len(cases), 3),
        "character_errors" if kind == "words" else "symbol_errors": round(wrong / long, 3),
        "median_ms": round(float(np.median(times))),
        "p90_ms": round(float(np.percentile(times, 90))),
        "wrong_lines_flagged": round(flagged[False][0] / max(flagged[False][1], 1), 3),
        "right_lines_flagged": round(flagged[True][0] / max(flagged[True][1], 1), 3),
    }
    path = bench.OUT / "device.json"
    totals = json.loads(path.read_text()) if path.exists() else {}
    totals[kind] = result
    path.write_text(json.dumps(totals, indent=1) + "\n")
    print(kind, json.dumps(result))


if __name__ == "__main__":
    main()
