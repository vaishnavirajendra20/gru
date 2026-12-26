# Offline report (Part 11.6)

Date: 2026-12-26. **EMULATOR-ONLY** (Android 17, x86_64 emulator). No real device has been tried; that is Q-059.

## Result

The automated checks ran with airplane mode on. No part of the app needs a network, and it holds no permission to use one.

## Airplane mode run

`tools/run_device_queue.ps1 -Airplane`; full table in `docs/device-results/emulator-sdk-gphone16k-x86-64-api37/results.md`.

- Device tests: 152 run, 1 failed, the rest passed or were skipped.
  - The failure was real: a bare number such as "4" was no longer accepted as the answer to an equation. Fixed, covered by a unit test, and `Stage5GateTest` then passed on the emulator.
  - `InkLoadTest` is skipped in the suite and run by the kill check instead: 10 of 10 rounds lost no saved stroke.
  - Other skips are tests whose sample files or book are not pushed by the runner (handwriting samples, acceleration probe, `Stage3GateTest`).
- A scripted student week (`StudentWeekTest`) went through import, asking, a spoken question's text path, notes with a checked line, a diagram, a test, learning progress and a backup.
- Handwriting readers: words 10.9% of characters wrong (100 cases); maths 67.5% exact, 13.8% of symbols wrong (40 cases). Drawn or public samples, not a measure of any student's writing.

Not covered offline by these checks: typing through every screen by hand, real speech into a microphone, the camera, and a real pen.

## Network audit

| Check | Result |
|---|---|
| Permissions, debug and release (`tools/check_permissions.py`) | 7, none of them `INTERNET` |
| Network code in main sources (`java.net`, `HttpURLConnection`, OkHttp, Retrofit, Ktor, `Socket`) | none found |
| Network or analytics libraries in `docs/licences/dependencies.md` | none found |
| The one web view (equations) | network loads, file access and content access all blocked |

## Optional online features

There are none. The app has no setting, account or service that would use a network.

## Still open

- Q-059: airplane mode by hand on each supported device.
- Each device's own speech voices: whether they work with no network depends on the voice data installed on it.

## Evaluation regression

`tools/eval_full.py` on the emulator, same day: `seed-library` and `seed-grounded` match their baselines. `seed-retrieval` refuses 19 of 20 unanswerable questions against a baseline of 20 (`rq-unanswerable-12`), the same miss as before this stage.
