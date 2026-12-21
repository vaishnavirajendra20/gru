# SPIKE-C - Stylus capture and on-device handwriting recognition

Status: DEVICE-PENDING (queue entry Q-004; needs a stylus device and handwriting samples; D-010) | Opened: 2026-12-21 | Part 0.5, task T0.5.3
Decision: NOT YET MADE. No numbers exist.

## Question
Can the app capture natural stylus writing (position, pressure, time) with low latency, store it losslessly, and recognise it on request on the device with useful accuracy (rule R12: handwriting is analysed only on request)?

## Why blocked
There is no stylus device: the Galaxy M55 is a phone without a stylus (`docs/devices/inventory.md`) and the emulator cannot produce real pressure, tilt or palm events. Handwriting samples from real people are also needed.

## Method (when unblocked)
1. Throwaway Compose canvas capturing `MotionEvent` points with pressure and timestamps (including historical points); store strokes in the planned stroke format.
2. Verify storage fidelity: write, read back and compare every point (x, y, pressure, time).
3. Run one on-device recogniser on sample writing from several people and styles (candidate names, UNVERIFIED licences and sizes: ML Kit Digital Ink Recognition, which downloads per-language models; an on-device LiteRT handwriting model). Math handwriting is measured later in Part 8.5, not here.
4. Measure ink latency (pen down to pixels) with a high-speed camera or the platform's frame timing, recognition accuracy and latency per line.

## Metrics
Ink latency, point-loss rate, stroke round-trip fidelity, word accuracy and character error rate on neat and on rushed writing, recognition latency per line, whether models work fully offline after install.

## Pass/fail thresholds (set BEFORE running)
| Metric | Go | Go with conditions | No-go |
|---|---|---|---|
| Stroke round-trip fidelity | 100% of points identical | 99.9%+ with documented rounding | lower |
| Ink latency (pen to screen) | 40 ms or less | 40-80 ms | over 80 ms |
| Word accuracy, neat writing | 90% or more | 80-90% | under 80% |
| Word accuracy, rushed writing | 70% or more | 55-70% | under 55% |
| Recognition latency per line (mid tablet) | 1 s or less | 1-3 s | over 3 s |
| Works offline after model install | yes | needs a one-time model download the owner approves | needs network each time |

## Raw results
None. Blocked.

## Fallback if no-go
Keep handwriting as ink only (still useful for notes); analysis on request renders the strokes to an image and treats them as low-confidence input; typed input stays the reliable path.

## Follow-ups
`docs/human-gates/HG-0-3-1.md` (stylus tablet); owner and friends write the sample set when a device exists.
