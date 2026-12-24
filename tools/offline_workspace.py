#!/usr/bin/env python3
"""Plan Part 4.10 (T4.10.1): the workspace with the network off, driven through the app's own screens.

    python -I tools/offline_workspace.py --serial emulator-5554 --out docs/eval-results/stage4-suite/offline-run.txt

Needs a debug build installed. It turns airplane mode on, adds its own file and notebook (named by the time, so
nothing already on the device is touched), and turns airplane mode off again. Exit code 0 only if every step passed.
"""
import argparse
import os
import re
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

APP = "com.gru.app"
ADB = os.environ.get("ADB") or str(Path(os.environ.get("LOCALAPPDATA", "")) / "Android/Sdk/platform-tools/adb.exe")


class Device:
    def __init__(self, serial):
        self.base = [ADB] + (["-s", serial] if serial else [])

    def run(self, *args):
        done = subprocess.run(self.base + list(args), capture_output=True, timeout=120)
        return done.stdout.decode("utf-8", "replace")

    def shell(self, command):
        return self.run("shell", command)

    def nodes(self):
        """What is on screen, as (words, left, top, right, bottom)."""
        self.shell("uiautomator dump /sdcard/gru-ui.xml")
        try:
            root = ET.fromstring(self.shell("cat /sdcard/gru-ui.xml"))
        except ET.ParseError:
            return []
        found = []
        for node in root.iter("node"):
            box = [int(v) for v in re.findall(r"\d+", node.get("bounds", ""))]
            for words in (node.get("text"), node.get("content-desc")):
                if words and len(box) == 4:
                    found.append((words, *box))
        return found

    def find(self, pattern, seconds=15, last=False):
        end = time.time() + seconds
        while True:
            hits = [n for n in self.nodes() if re.search(pattern, n[0])]
            if hits:
                return hits[-1] if last else hits[0]
            if time.time() > end:
                raise AssertionError(f"not on screen: {pattern}")
            time.sleep(1)

    def missing(self, pattern):
        return not any(re.search(pattern, n[0]) for n in self.nodes())

    def tap(self, pattern, seconds=15, last=False):
        _, left, top, right, bottom = self.find(pattern, seconds, last)
        self.shell(f"input tap {(left + right) // 2} {(top + bottom) // 2}")
        time.sleep(1.5)

    def scroll_to(self, pattern, tries=6):
        for _ in range(tries):
            if not self.missing(pattern):
                return
            self.shell("input swipe 500 1600 500 800 300")
            time.sleep(1)
        raise AssertionError(f"not found by scrolling: {pattern}")

    def type(self, words):
        self.shell("input text " + words.replace(" ", "%s"))
        time.sleep(1)

    def hide_keyboard(self):
        """Back only if the keyboard is up, so that it never leaves a screen."""
        if "mInputShown=true" in self.shell("dumpsys input_method"):
            self.back()

    def back(self):
        self.shell("input keyevent 4")
        time.sleep(1.5)

    def start(self):
        self.shell(f"am start -W -n {APP}/.MainActivity")
        self.find(r"^Library$", 40)  # the launcher has a "Home" of its own

    def restart(self):
        self.shell(f"am force-stop {APP}")
        self.start()

    def go(self, place):
        """A place in the bar or rail; a screen below one of them is left first."""
        for _ in range(5):
            if not self.missing(r"^Library$"):
                break
            self.back()
        self.tap(rf"^{place}$", last=True)


def steps(device, stamp):
    name = f"offline{stamp}"
    notebook = f"Book{stamp}"
    typed = f"written offline {stamp}"

    def airplane():
        device.shell("cmd connectivity airplane-mode enable")
        time.sleep(3)
        assert device.shell("settings get global airplane_mode_on").strip() == "1", "airplane mode is off"

    def import_file():
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / f"{name}.txt"
            source.write_text("osmosis " * 60 + f"\n\nMitochondria release energy from glucose.\nRun {stamp}.\n", encoding="utf-8")
            device.run("push", str(source), f"/sdcard/Download/{name}.txt")
        device.restart()
        device.go("Library")
        device.tap(r"^Import files$")
        device.tap(rf"^{name}\.txt$", 30)
        device.scroll_to(rf"^{name}$")

    def open_and_read():
        device.scroll_to(r"^Open$")
        device.tap(r"^Open$")
        device.find(r"^Page 1\. .*osmosis", 30)

    def highlight():
        _, left, top, right, bottom = device.find(r"^Page 1\. ")
        x = left + (right - left) // 5
        y = top + int((bottom - top) * 0.067)
        device.shell(f"input swipe {x} {y} {x} {y} 900")
        time.sleep(1.5)
        device.tap(r"^More$")
        device.tap(r"^Highlight")
        device.tap(r"^(Highlights|Tools)$")
        if device.missing(r"(?i)osmosis"):
            device.tap(r"^Highlights$")
        device.find(r"^osmosis")
        device.back()

    def write_notes():
        device.go("Notes")
        device.tap(r"^New notebook$")
        device.type(notebook)
        device.tap(r"^(Create|Save|OK)$")
        device.tap(rf"^{notebook}$")
        device.tap(r"^Add text$")
        device.tap(r"^Your note$")
        device.type(typed)
        device.hide_keyboard()
        device.scroll_to(r"^Add handwriting$")
        device.tap(r"^Add handwriting$")
        device.find(r"^Done$")
        device.shell("input stylus swipe 300 900 800 1100 400")
        time.sleep(1.5)
        device.tap(r"^Done$")

    def search():
        device.go("Library")
        device.tap(r"^Search your files$")
        device.type("glucose")
        device.hide_keyboard()
        device.scroll_to(rf"^{name}")
        device.go("Notes")
        device.tap(r"^Search your notes$")
        device.type(str(stamp))
        device.hide_keyboard()
        device.find(rf"{notebook}")

    def navigate():
        for place, shows in (("Home", "Continue studying"), ("Tutor", "Ask the model"), ("Settings", "Theme"), ("Home", "Home")):
            device.go(place)
            device.find(rf"^{shows}$")

    def survive_restart():
        device.restart()
        device.find(rf"^{name}$")
        device.go("Notes")
        device.tap(rf"^{notebook}$")
        device.find(rf"{typed}")
        device.scroll_to(r"^Write on it$")
        device.go("Library")
        device.scroll_to(rf"^{name}$")
        device.scroll_to(r"^Open$")
        device.tap(r"^Open$")
        device.tap(r"^(Highlights|Tools)$")
        if device.missing(r"^osmosis"):
            device.tap(r"^Highlights$")
        device.find(r"^osmosis")

    return [
        ("airplane mode on", airplane),
        ("import a file", import_file),
        ("open and read it", open_and_read),
        ("highlight a word", highlight),
        ("notebook with typed text and handwriting", write_notes),
        ("search files and notes", search),
        ("move between the screens", navigate),
        ("restart and find it all again", survive_restart),
    ]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--serial")
    parser.add_argument("--out")
    args = parser.parse_args()
    device = Device(args.serial)
    stamp = int(time.time())
    model = device.shell("getprop ro.product.model").strip()
    release = device.shell("getprop ro.build.version.release").strip()
    lines = [f"Offline workspace run, {time.strftime('%Y-%m-%d %H:%M')}, {model}, Android {release}"]
    failed = False
    try:
        for label, step in steps(device, stamp):
            if failed:
                lines.append(f"SKIPPED {label}")
                continue
            began = time.time()
            try:
                step()
                lines.append(f"PASS {label} ({time.time() - began:.0f} s)")
            except (AssertionError, subprocess.TimeoutExpired) as error:
                failed = True
                seen = " | ".join(n[0][:40] for n in device.nodes())[:600]
                lines.append(f"FAIL {label}: {error}\n     on screen: {seen}")
            print(lines[-1], flush=True)
    finally:
        device.shell("cmd connectivity airplane-mode disable")
    crashes = [l for l in device.shell("logcat -d -b crash").splitlines() if APP in l]
    lines.append(f"crash log lines naming the app: {len(crashes)}")
    lines.append("RESULT: " + ("FAIL" if failed or crashes else "PASS"))
    print("\n".join(lines[-2:]))
    if args.out:
        Path(args.out).parent.mkdir(parents=True, exist_ok=True)
        Path(args.out).write_text("\n".join(lines) + "\n", encoding="utf-8")
    return 1 if failed or crashes else 0


if __name__ == "__main__":
    sys.exit(main())
