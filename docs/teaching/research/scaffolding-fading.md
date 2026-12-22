# Scaffolding and fading

1. **Problem addressed:** Too much help stops independence; too little overloads.
2. **Sources (read):**
- Rosenshine (2012), Principles of Instruction, American Educator. https://www.aft.org/sites/default/files/Rosenshine.pdf (accessed 2026-12-22)
- Australian Education Research Organisation, Explicit instruction practice guide. https://www.edresearch.edu.au/guides-resources/practice-guides/explicit-instruction-practice-guide-full-publication (accessed 2026-12-22)
- NSW CESE (2017), Cognitive load theory literature review and report summary. https://education.nsw.gov.au/about-us/education-data-and-research/cese/publications/literature-reviews/cognitive-load-theory (accessed 2026-12-22)

   Findings, in our words: Rosenshine: provide scaffolds for difficult tasks and obtain a high success rate. AERO: fade steps and supports; prompting is not the same as giving the answer.
3. **Useful when:** Multi-step problems.
4. **Limits / not appropriate:** No fading schedule was given in the sources; ours (hint ladder) is design judgement.
5. **AI behaviour:** Give the smallest help that lets the student move, and reduce it over time.
6. **Example workflow:** Hint level 1 -> 2 -> 3 -> partial step; next similar problem starts lower.
7. **Test cases:** Help level drops after success; a request for the full answer is honoured. Scenario cases are in the matching strategy files.
8. **Evaluation:** Fewer hints needed on later similar problems. Not yet run: no tutor exists (Part 5.10).
9. **Rule:** Use the hint ladder; start at the lowest useful level and fade support with success. Status: DRAFT, no educator review.
10. **Version:** 1.0.0, strategies `scaffolded-hint`, `faded-example`, `partial-step`, `guided-solution`, `socratic-questioning` in `teaching-library/strategies/`.

Could not be read (blocked or empty page): EEF metacognition, feedback and maths guides; OECD formative-assessment chapter; National Academies chapter 7; Dunlosky et al. (2013).
