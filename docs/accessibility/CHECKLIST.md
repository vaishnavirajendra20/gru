# Accessibility checklist (Part 4.9, UX spec 6.3 and 7)

Result: PASS (test), PASS (emulator: tried by hand on 2026-12-24), NOT TRIED, or NOT BUILT. Nothing here was tried
on a real device, with TalkBack listening, or by a person who relies on these supports.

| # | Check | How | Result |
|---|---|---|---|
| 1 | Every control has a name | `AccessibilityTest`, the five rail screens | PASS (test) |
| 2 | Every control has at least 48 dp to touch | `AccessibilityTest`, the five rail screens | PASS (test) |
| 3 | Each rail screen has a heading | `AccessibilityTest` | PASS (test) |
| 4 | Ctrl+1 to Ctrl+5 go to the rail's places | `AccessibilityTest` (Ctrl+5) | PASS (test) |
| 5 | Keyboard focus is plain to see | Tab on Home | PASS (emulator) |
| 6 | Every screen can be worked by Tab, arrows, Enter and Esc alone | each screen | NOT TRIED beyond Home |
| 7 | Reader shortcuts; Ctrl+Z and Ctrl+Y on a drawing | keyboard | NOT TRIED in this part |
| 8 | A page of a file is read out with its words; its marks are actions | TalkBack | NOT TRIED (built) |
| 9 | Reading order matches what is seen; new answers are announced | TalkBack | NOT TRIED |
| 10 | 200% text: nothing cut off (rail screens, reader on a narrow screen) | font scale 2.0 | PASS (emulator) |
| 11 | 130% text, and 200% on notebook page, drawing, models and dialogs | font scale | NOT TRIED |
| 12 | High-contrast colours are at least 7 to 1 | `ContrastTest` | PASS (test) |
| 13 | Light, dark and device themes; high contrast on screen | Settings | PASS (emulator, dark high contrast) |
| 14 | Wider spacing of letters and lines | Settings | PASS (emulator) |
| 15 | Less on screen: short Home, tools folded above a page | Settings | PASS (emulator) |
| 16 | Break suggestion after the chosen time | Settings | NOT TRIED (needs 20 minutes) |
| 17 | "Remove animations" is respected | Compose follows the system animator scale | NOT TRIED |
| 18 | A dyslexia-friendly typeface (OpenDyslexic) | Settings; Home at 100% and 200% text | PASS (emulator) |
| 19 | Read aloud with word highlighting | hook only (`ReadAloud`); engine is Stage 9 | NOT BUILT |
| 20 | Diagrams have a text outline | diagrams are Part 9.6 | NOT BUILT |

Note on 1 and 2: the test measures what is on screen when each screen opens, not what is further down or in menus.
