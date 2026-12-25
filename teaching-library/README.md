# teaching-library

Data, not code; the running app cannot change it.

- `strategies/*.json` (schema in `schema/`), `rules/modes-v1.json`, `rules/selection-v1.json` (which signal picks which strategy), `rules/explainer-v1.json`.
- `release.json` lists the released version and checksum of every strategy. `python tools/check_teaching.py` fails when a file differs from its release.
- All entries are **draft**: written by the project from the sources they list, with no teacher review (owner decision, 2026-12-25). What was read and what was only seen in a search summary is marked in each reference; the findings are in `docs/teaching/research/evidence-2026-12.md`.

## Releasing a change
1. Edit the strategy and raise its `version`.
2. Put the new version and SHA-256 (of the file with LF line ends) in `release.json` and raise `release`.
3. Raise `teachingStrategies` in `versions.json` (`tools/bump_version.ps1`) and record why in `DECISION_LOG.md`.
4. Run `python tools/check_teaching.py`, the unit tests and `python tools/eval_full.py`.
5. A teacher's sign-off, if there is ever one, goes in `release.json` under `teacherSignOff`.
