# Stage 9: visual learning and voice (Part 9.10)

2026-12-26. Everything here is from a PC and an Android emulator (phone-sized, on that PC). **No tablet, no live voice,
no student and no teacher.** Times are EMULATOR-ONLY.

## Diagrams
| What | Result | How |
|---|---|---|
| Links the rules find, documents used while writing them | precision 20/24, recall 20/29 | `ExtractionDatasetTest`, `datasets/diagram/v1` |
| Links the rules find, other documents | precision 22/37, recall 22/47 on the first run; 25/34 and 25/47 after two general fixes (so no longer unseen) | same |
| Links from a file that carry a sentence of that file | 71 of 71, over 17 diagrams from the six seed documents | `SourceLinkTest` |
| Links whose sentence does not bear them out (causes included, 22 of them) | none | the audit in `SourceLinkTest` |
| Extra links from the small model (Qwen3.5 0.8B), 36 passages | 2 kept, **neither matching the labelled links**, 191 s, peak 1.3 GB | `Stage9GateTest`, `device.txt` |

The labels were made in the project that wrote the rules: a rough guide only. A sentence being in the file does not show
the link is the right reading of it; nobody has checked that (HG-EXPERT). **The model's extra links are not worth the
time as they stand**; the option is off by default and its links are drawn dashed.

## Speech to text
| Model (int8) | Read English (73) | Accented English (93) | Study sentences, computer voices (60) | Time / audio length on the PC |
|---|---|---|---|---|
| Moonshine tiny | 10.4 % | 32.5 % | 4.6 % | 0.02-0.03 |
| Moonshine base | 8.3 % | 27.3 % | 4.3 % | 0.03-0.05 |
| Whisper tiny.en | 11.8 % | 32.8 % | 6.9 % | 0.05-0.09 |
| **Whisper base.en (used)** | 10.2 % | 22.6 % | 6.2 % | 0.09-0.14 |

Word error rates (`speech.json`, `tools/eval_speech.py`). Numbers written as digits count as errors, so the study
column overstates them. On the emulator the app's own code wrote the same words as the PC reference on 28 of 30
recordings, median 1.3-1.4 s, longest 4.3 s. Battery not measured. About one accented word in five is wrong, so the
student has to read what was heard before sending it; the app never sends it by itself.

## Reading aloud
The emulator offers 9 English voices that need no network. First word about 1 s after asking; words are reported as
spoken and marked. How the voices sound to a student is not judged; battery not measured.

## Offline and interruptions (airplane mode on)
| Check | Result |
|---|---|
| Recorded question written down, answered from a file, read back | worked: 2.5 s to text, 13 s to answer (Qwen3 0.6B), answer read to the end |
| Making a diagram | worked |
| Leaving the app while it reads | reading stopped |
| Another request taking the sound while it reads (what a call does) | paused, then carried on to the end (`SystemSpeechTest`) |
| A faked call on the emulator | it never asked for the sound, so nothing paused: **a real call is untested** |

The recorded question went in as a file, not through the microphone. The microphone itself is covered by
`MicRecorderTest` (it opens, gives 16 kHz audio and closes); speaking into the app was not tried.

A first run of the call check showed that the reader did not tell the screen it had been paused, and used the audio
type meant for screen readers; both were changed before the test above.
