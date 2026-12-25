# Stage 8 evaluation: handwriting

2026-12-26. PC and phone emulator (x86) only. **No tablet, no stylus, no person wrote or reviewed anything.** The handwriting is from public collections (`datasets/handwriting/README.md`), so these figures say how the readers do on strangers' writing, not on the owner's.

## Reading (Q10)

| | Words (PP-OCRv6 medium) | Maths (TexTeller 3 int8) |
|---|---|---|
| Samples | 150 lines, one per writer | 200 formulas on PC, the first 40 on the emulator |
| Exactly right (PC) | 31% of lines | 52% of formulas |
| Characters or symbols wrong (PC) | 12.8% (56% of words) | 33% |
| Exactly right / wrong (emulator) | 30% / 11.7% | 68% / 14% (the easier 40; quote 52%) |
| Time on emulator, middle / slow tenth | 69 / 105 ms a line | 1.3 / 2.1 s a formula |
| Download | 77 MB | 317 MB |
| Wrong lines the app flags | 92% | **23%** |
| Right lines it flags anyway | 44% | 0% |

The other readers tried are in `readers-text.json` and `readers-maths.json` (D-087).

**Q10 is not met in full.** It asks for uncertain regions to be always flagged. They are not, above all for maths, where the reader is often sure and wrong. What protects the student is that nothing is explained or checked until they confirm the reading, and a maths reading carries a warning to check every line.

## Harder writing (changed by rule, not other people's styles)

Share exactly right / share of characters or symbols wrong (`robustness.json`, PC; maths on 60 formulas).

| | Words | Maths |
|---|---|---|
| As written | 31% / 13% | 67% / 14% |
| Unsteady hand (line drifts) | 21% / 14% | 52% / 19% |
| Slanted | 27% / 13% | 60% / 13% |
| Fast (a third of the points) | 18% / 18% | 68% / 14% |
| Every point jittering | 23% / 16% | 15% / 100% |

The last row is far rougher than pen hardware produces, but it shows the maths reader can fail completely (runaway output). Smoothing the strokes before reading mended most of that row and cost accuracy on slanted and fast writing, so it was not adopted (D-094).

## Layout

On 120 made-up pages of real lines (columns, paragraphs, side notes) not used while setting the rules, 659 of 660 parts were found and no page was wrong without saying it was unsure (`layout.json`). Real crowded pages were not measured.

## In the app, on the emulator

A three-line solution drawn by script was read exactly, the wrong line was found and marked on the writing, a lasso around one line read only that line, and "All pages" read the drawing. The drawn digits are regular; this shows the parts are connected, not how well anyone's writing is read. Summarize, Explain and Practice ran without a tutor model installed; **their answers with a model were not tried**.

## Originals

The stroke file is byte for byte the same after reading and correcting (`ReadingTest`). Stroke files survived 10 of 10 forced kills (Part 8.1).

## Not done

Tablet, stylus, battery and thermal figures; anyone's real writing; expert review of the checking (HG-EXPERT). Queued as Q-049 to Q-052. Feature matrix: no tier is promised.
