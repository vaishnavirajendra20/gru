# Diagram relations, v1

The relations that the six documents in `../../seed-docs/v1` state, marked by the agent that wrote the extractor
(2026-12-26), not by a teacher or student. `dev` documents were looked at while writing the rules; `test` documents
were labelled before the rules were written and not used to shape them. The list is small and one person's view of
what counts, so the figures are a rough guide only (HG-EXPERT not done).

One JSON object a line: `document`, `split`, `from`, `relation` (is_a, part_of, causes, depends_on, compares,
precedes), `to`. A found relation counts when the kind matches and each end contains the labelled words.
