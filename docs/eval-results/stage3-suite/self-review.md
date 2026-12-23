# Audit of the automatic groundedness judgments (T3.10.4)

Self-review by the agent, 2026-12-24: nobody was available for HG-EXPERT, which is optional. All 44 answers of the
baseline run (`predictions.jsonl`) were read against the gold passages.

**Result:** the automatic score (at least half of the answer's longer words and numbers appear in the right passages)
reads 1.00, and it is too kind.

- One answer states something false and still scores as grounded. `rq-atoms-bonding-p05-1` says that group 1 and
  group 17 "have the same number of outer-shell electrons". The passage says that of elements in the *same* group.
  Every word is in the source; the sentence is not. So 43 of 44 answers hold no false statement.
- Six of the eight answered two-file questions (`lib-02, 04, 06, 07, 09, 10`) answer only one half. What they say is
  right. `citation_coverage` was added to show this; groundedness cannot.
- The other answers agree with the passages.

Read groundedness as "uses the words of the right passage", not as "is correct".

## Sample for a teacher (optional)

Judge each as right, incomplete or wrong. The questions are in `datasets/*/v1/questions.jsonl`, the passages in
`datasets/seed-docs/v1/passages.jsonl`, and the answers in `predictions.jsonl` under the same ids:
`rq-algebra-basics-p02-2`, `rq-mechanics-p05-2`, `rq-atoms-bonding-p05-1`, `rq-reactions-moles-p05-2`, `gr-04`,
`gr-07`, `lib-02`, `lib-03`, `lib-06`, `lib-10`.
