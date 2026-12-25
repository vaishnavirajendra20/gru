#!/usr/bin/env python3
"""The tutor's own cases (Stage 5) run with the real model on a device or emulator. The results are printed and kept
under docs/eval-results/stage5; nothing is compared with a baseline.

  python tools/eval_tutor.py actions

The model is read from GRU_MODELS, or ~/gru-models. A device or emulator has to be running. GRU_TUTOR_MODEL names
another model file there, and GRU_TUTOR_OUT another folder for the results, to compare models.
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
    suite = sys.argv[1] if len(sys.argv) > 1 else "actions"
    models = pathlib.Path(os.environ.get("GRU_MODELS") or pathlib.Path.home() / "gru-models")
    model = models / (os.environ.get("GRU_TUTOR_MODEL") or "Qwen3-0.6B.litertlm")
    if not model.is_file():
        sys.exit(f"missing model file {model}")
    adb("push", str(model), REMOTE)
    adb("shell", "chmod", "644", REMOTE)
    try:
        adb("logcat", "-G", "16M")
        adb("logcat", "-c")
        test = subprocess.run(
            [GRADLE, ":benchmark:connectedDebugAndroidTest",
             f"-Pandroid.testInstrumentationRunnerArguments.class=com.gru.app.benchmark.TutorSuiteTest#{suite}", "-q"],
            cwd=ROOT,
        )
        lines = [line.split("TUTOR ", 1)[1] for line in adb("logcat", "-d", "-s", "System.out:I").splitlines() if "TUTOR " in line]
    finally:
        adb("shell", "rm", "-f", REMOTE)
    if test.returncode != 0 or not lines:
        sys.exit("the run failed")
    out = ROOT / (os.environ.get("GRU_TUTOR_OUT") or "docs/eval-results/stage5")
    out.mkdir(parents=True, exist_ok=True)
    (out / f"{suite}.jsonl").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
