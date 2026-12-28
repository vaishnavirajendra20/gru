#!/usr/bin/env python3
"""Fails if the app's merged manifest asks for a permission that is not on the allow-list (D-018, D-128).

Run after a build:  python tools/check_permissions.py
Add a permission here only with a decision-log entry.
"""
import re
import sys
from pathlib import Path

ALLOWED = {
    "android.permission.POST_NOTIFICATIONS",  # revision reminders, opt-in, no content (D-110)
    "android.permission.RECORD_AUDIO",  # speaking a question; audio is never saved (D-101)
    "android.permission.INTERNET",  # only the opt-in cloud model with the user's own key (D-128)
    "android.permission.ACCESS_NETWORK_STATE",  # WorkManager, and whether to try the cloud model
    "android.permission.FOREGROUND_SERVICE",  # WorkManager
    "android.permission.RECEIVE_BOOT_COMPLETED",  # WorkManager
    "android.permission.WAKE_LOCK",  # WorkManager
    "com.gru.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",  # AndroidX, app-private
}

root = Path(__file__).resolve().parent.parent / "app" / "build" / "intermediates" / "merged_manifests"
manifests = sorted(root.glob("*/*/AndroidManifest.xml"))
if not manifests:
    sys.exit("No merged manifest found: build the app first (gradlew assembleDebug).")
bad = False
for manifest in manifests:
    text = re.sub(r"<!--.*?-->", "", manifest.read_text(encoding="utf-8"), flags=re.S)
    asked = set(re.findall(r'<uses-permission(?:-sdk-23)?\s[^>]*?android:name="([^"]+)"', text))
    for name in sorted(asked - ALLOWED):
        print(f"NOT ALLOWED in {manifest.parent.parent.name}: {name}")
        bad = True
    print(f"{manifest.parent.parent.name}: {len(asked)} permissions")
sys.exit(1 if bad else 0)
