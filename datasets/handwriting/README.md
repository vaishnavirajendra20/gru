# Handwriting test data

**No handwriting is stored in this project.** The public collections used to measure the readers do not all allow their data to be passed on, so they are downloaded to `GRU_MODELS/hwdata/` by whoever wants to repeat the figures, and only totals are committed (`docs/eval-results/stage8/`).

| Collection | What it is | Used for | Terms |
|---|---|---|---|
| [BRUSH](https://github.com/brownvc/decoupled-style-descriptors) (Brown University) | English lines written with a stylus, 170 writers | words; layout pages | non-commercial only; nothing trained on it is used here |
| [MathWriting excerpt](https://storage.googleapis.com/mathwriting_data/mathwriting-2024-excerpt.tgz) (Google) | handwritten formulas as strokes | maths | CC BY-NC-SA 4.0 |

Words: 150 lines, one per writer, picked with a fixed seed. Maths: the 200 human samples of the excerpt's `test` and `valid` parts; settings were chosen on its `train` part.

Not collected: samples from the owner and friends (plan T8.2.1), because there is to be no testing with people for now.
