#!/usr/bin/env python3
"""The full evaluation (plan T3.10.3): the app imports, searches and answers on the gold sets on a device, and the
harness compares with the stored baseline. About 20 minutes on an emulator.

  python tools/eval_full.py [--accept-baseline] [--retrieval-only] [--avd Pixel_8]

Models are read from GRU_MODELS, or ~/gru-models. With no device connected the emulator named by --avd is started.
"""
import argparse
import os
import pathlib
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "eval-results" / "stage3-suite"
SETS = ["seed-retrieval/v1", "seed-library/v1", "seed-grounded/v1"]
TEST = "com.gru.app.benchmark.EvaluationSuiteTest"

SDK = pathlib.Path(os.environ.get("ANDROID_HOME") or pathlib.Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk")
ADB = str(SDK / "platform-tools" / "adb")
GRADLE = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))


def run(*command, **more):
    return subprocess.run(command, cwd=ROOT, text=True, encoding="utf-8", errors="replace", **more)


def adb(*args):
    return run(ADB, *args, capture_output=True).stdout


def devices():
    return [line.split()[0] for line in adb("devices").splitlines()[1:] if line.endswith("\tdevice")]


def start_emulator(avd):
    subprocess.Popen([str(SDK / "emulator" / "emulator"), "-avd", avd, "-memory", "8192", "-no-window", "-no-audio",
                      "-no-boot-anim", "-no-snapshot"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for _ in range(120):
        time.sleep(5)
        if devices() and adb("shell", "getprop", "sys.boot_completed").strip() == "1":
            time.sleep(20)
            return
    sys.exit("the emulator did not start")


def push(models, retrieval_only):
    files = {
        "gru-embed.onnx": models / "model_qint8_avx512.onnx",
        "gru-det.onnx": models / "ocr" / "PP-OCRv5_mobile_det.onnx",
        "gru-rec.onnx": models / "ocr" / "en_PP-OCRv5_mobile_rec.onnx",
    }
    if not retrieval_only:
        files["gru-model.litertlm"] = models / "Qwen3-0.6B.litertlm"
    for name, source in files.items():
        if not source.is_file():
            sys.exit(f"missing model file {source}")
        adb("push", str(source), f"/data/local/tmp/{name}")
        adb("shell", "chmod", "644", f"/data/local/tmp/{name}")
    return list(files)


def measure(retrieval_only):
    adb("logcat", "-G", "16M")
    adb("logcat", "-c")
    test = run(GRADLE, ":benchmark:connectedDebugAndroidTest",
               f"-Pandroid.testInstrumentationRunnerArguments.class={TEST}",
               f"-Pandroid.testInstrumentationRunnerArguments.answers={str(not retrieval_only).lower()}", "-q")
    if test.returncode != 0:
        sys.exit("the evaluation test failed")
    lines = adb("logcat", "-d", "-s", "System.out:I").splitlines()
    found = [line.split("SUITE ", 1)[1] for line in lines if "SUITE " in line]
    predictions = [f.split(" ", 1)[1] for f in found if f.startswith("prediction ")]
    resources = [f.split(" ", 1)[1] for f in found if f.startswith("resources ")]
    if not predictions or not resources:
        sys.exit("no results: were the models readable?")
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "predictions.jsonl").write_text("\n".join(predictions) + "\n", encoding="utf-8", newline="\n")
    (OUT / "resources.json").write_text(resources[-1] + "\n", encoding="utf-8", newline="\n")
    print(resources[-1])


def score(accept):
    passed = True
    for dataset in SETS:
        args = f"--dataset {dataset} --component device-replay --predictions docs/eval-results/stage3-suite/predictions.jsonl"
        args += " --out docs/eval-results/stage3-suite --baseline-dir docs/eval-results/baseline"
        if accept:
            args += " --accept-baseline"
        print(f"== {dataset}")
        passed &= run(GRADLE, ":tools:eval:eval", f"-PevalArgs={args}", "-q").returncode == 0
    return passed


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-baseline", action="store_true")
    parser.add_argument("--retrieval-only", action="store_true", help="no language model; the gate stays unmet")
    parser.add_argument("--avd", default="Pixel_8")
    args = parser.parse_args()
    models = pathlib.Path(os.environ.get("GRU_MODELS") or pathlib.Path.home() / "gru-models")
    started = not devices()
    if started:
        start_emulator(args.avd)
    pushed = []
    try:
        pushed = push(models, args.retrieval_only)
        measure(args.retrieval_only)
    finally:
        for name in pushed:
            adb("shell", "rm", "-f", f"/data/local/tmp/{name}")
        if started:
            adb("emu", "kill")
    if not score(args.accept_baseline):
        return 1
    # A baseline of retrieval alone says nothing about answering.
    if args.retrieval_only:
        return 0
    return run(sys.executable, "tools/eval_fingerprint.py", "--write").returncode


if __name__ == "__main__":
    sys.exit(main())
