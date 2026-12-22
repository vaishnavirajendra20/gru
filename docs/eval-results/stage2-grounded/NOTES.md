## Notes
- The agent read the seven replies listed above and found them all correct; they differ only in wording. No teacher has checked them.
- First run, with constrained decoding: **0 of 30 answered**. The model returned `", "` with `notFound: true` for every question, so its refusals meant nothing. Fixed by validating the reply instead of constraining it (D-032).
- Probing the same model showed that without the checks it answers some unanswerable questions from its own memory and cites a source. The refusals above depend on the citation and word-overlap checks, not on the model alone.
- One passage per page, short and on one topic, with questions written from them. Real textbooks will do worse.
