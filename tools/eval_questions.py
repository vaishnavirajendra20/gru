#!/usr/bin/env python3
"""Stage 7 runs with the real model on a device or emulator. The results are printed and kept under
docs/eval-results/stage7.

  python tools/eval_questions.py QuestionSuiteTest QUESTION questions

The model is read from GRU_MODELS, or ~/gru-models; GRU_TUTOR_MODEL names another model file there, and the results
then carry that file's name.
"""
import os
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
SDK = pathlib.Path(os.environ.get("ANDROID_HOME") or pathlib.Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk")
ADB = str(SDK / "platform-tools" / "adb")
GRADLE = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))
REMOTE = "/data/local/tmp/gru-model.litertlm"


def adb(*args):
    return subprocess.run([ADB, *args], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    test_class, tag, name = sys.argv[1], sys.argv[2], sys.argv[3]
    other = os.environ.get("GRU_TUTOR_MODEL")
    models = pathlib.Path(os.environ.get("GRU_MODELS") or pathlib.Path.home() / "gru-models")
    model = models / (other or "Qwen3-0.6B.litertlm")
    if not model.is_file():
        sys.exit(f"missing model file {model}")
    adb("push", str(model), REMOTE)
    adb("shell", "chmod", "644", REMOTE)
    try:
        adb("logcat", "-G", "16M")
        adb("logcat", "-c")
        test = subprocess.run(
            [GRADLE, ":benchmark:connectedDebugAndroidTest",
             f"-Pandroid.testInstrumentationRunnerArguments.class=com.gru.app.benchmark.{test_class}", "-q"],
            cwd=ROOT,
        )
        mark = tag + " "
        lines = [line.split(mark, 1)[1] for line in adb("logcat", "-d", "-s", "System.out:I").splitlines() if mark in line]
    finally:
        adb("shell", "rm", "-f", REMOTE)
    if test.returncode != 0 or not lines:
        sys.exit("the run failed")
    out = ROOT / "docs" / "eval-results" / "stage7"
    out.mkdir(parents=True, exist_ok=True)
    suffix = "-" + pathlib.Path(other).stem if other else ""
    (out / f"{name}{suffix}.jsonl").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(f"{len(lines)} records in {out / f'{name}{suffix}.jsonl'}")


if __name__ == "__main__":
    main()
