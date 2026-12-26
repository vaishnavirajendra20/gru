# Stage 11 battery and heat (Part 11.5)

**No battery or thermal profile has been measured.** An emulator has no battery that drains and no chip that heats, so T11.5.1 (2 to 3 hour sessions on each tier) is NOT-RUN (Q-058). What follows is what the app does, checked by unit tests and by faking the state on the emulator.

| State | What the app does | Checked |
|---|---|---|
| Thermal status severe | Background indexing waits and is taken up later; long replies are cut to 256 tokens (from 384); a notice on every screen says so | unit test; notice seen on the emulator with `cmd thermalservice override-status 3` and gone after reset |
| Thermal status critical | As above, and the tutor model leaves memory; it loads again on the next question | unit test |
| Battery at 15% or less, or power saving, not charging | Background indexing waits; an idle model is released after 30 s instead of 5 min | unit tests |
| Model not used for 5 minutes | Released | unit test |
| Indexing while the tutor is replying | Waits for the reply to end, so two models do not run at once | unit test |

Constrained (structured) replies are never cut: half a structured reply is useless and would only be asked for again.

The thresholds (severe, 15%, 256 tokens, 5 min) are DRAFT. Importing and reading scans are not put off: the student asked for them and is waiting.
