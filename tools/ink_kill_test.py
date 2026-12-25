#!/usr/bin/env python3
"""Kills the app while it is saving strokes and checks that none that was reported saved is gone (plan T8.1.2).

  python tools/ink_kill_test.py [rounds]      a device or emulator has to be running
"""
import os
import random
import re
import subprocess
import sys
import time

PACKAGE = "com.gru.app.feature.notebook.test"
RUNNER = f"{PACKAGE}/androidx.test.runner.AndroidJUnitRunner"
CLASS = "com.gru.app.feature.notebook.InkLoadTest"
ADB = os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk", "platform-tools", "adb.exe")
ADB = ADB if os.path.exists(ADB) else "adb"


def adb(*args):
    return subprocess.run([ADB, *args], capture_output=True, text=True, check=False).stdout


def instrument(method, *extra):
    return ["shell", "am", "instrument", "-w", "-e", "class", f"{CLASS}#{method}", *extra, RUNNER]


def numbers(key):
    return [int(n) for n in re.findall(rf"{key}=(\d+)", adb("logcat", "-d", "-s", "InkLoad:I"))]


def main():
    rounds = int(sys.argv[1]) if len(sys.argv) > 1 else 10
    lost = 0
    for number in range(rounds):
        adb("shell", "run-as", PACKAGE, "rm", "-rf", "files/ink-load")
        adb("logcat", "-c")
        writing = subprocess.Popen(
            [ADB, *instrument("strokesSavedUntilTheProcessIsKilled", "-e", "inkPhase", "write")],
            stdout=subprocess.DEVNULL,
        )
        until = time.time() + 30
        while not numbers("saved") and time.time() < until:
            time.sleep(0.2)
        time.sleep(random.uniform(0.2, 3.0))
        adb("shell", "am", "force-stop", PACKAGE)
        writing.wait(timeout=30)
        saved = max(numbers("saved"), default=0)
        result = adb(*instrument("whatWasSavedBeforeTheKillIsAllThere", "-e", "inkPhase", "check", "-e", "inkSaved", str(saved)))
        good = saved > 0 and "OK (1 test)" in result
        lost += not good
        print(f"round {number + 1}: saved before the kill {saved}, found {max(numbers('found'), default=0)}, {'ok' if good else 'FAILED'}")
    print(f"{rounds - lost}/{rounds} rounds lost nothing")
    sys.exit(1 if lost else 0)


if __name__ == "__main__":
    main()
