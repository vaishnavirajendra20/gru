# Chemistry (content written for 15-18; the app is now for 12-18, D-124)

Status: draft, written for this project. **No subject teacher has reviewed it** (owner decision, 2026-12-25).
Launch scope: **full verified reasoning** for formula masses, moles and equation balancing; best effort for the rest.

## Notation
Element symbols, formulas with subscripts and brackets (`Ca(OH)2`), charges (`SO4^2-`), reaction arrows (`->`, `→`, `⇌`), state symbols, `mol`, `g/mol`, `mol/dm^3`.

## Question types
Balance an equation, molar mass, mass-mole-particle conversion, limiting reagent, concentration, explain bonding or trends, name compounds.

## Typical mistakes
| Mistake | Example | Class |
|---|---|---|
| Subscripts changed to balance | `H2O` written `H2O2` | BALANCING |
| Atoms or charge not balanced | `H2 + O2 -> H2O` | BALANCING |
| Mass and moles used as each other | ratio applied to grams | WRONG_FORMULA |
| Both reactants said to be used up | no limiting reagent found | FALSE_ASSUMPTION |
| Unit slip | `cm^3` used as `dm^3` | UNITS |

## How it is checked
Formulas are parsed and atoms and charge counted; balancing is solved exactly; molar masses come from a table of standard atomic weights. Mechanisms, trends and naming are **not** verified.

## Hint ladder variations
Count one element at a time; convert to moles before comparing; name the given and wanted substance first.

## Test formats
Balance, numeric with unit, multiple choice, explain-why.

## Source-document features
Equations with arrows, periodic-table extracts, tables of data, worked mole calculations.

## Sources
- Gauchon and Méheut (2007), limiting reactant: https://pubs.rsc.org/en/content/articlehtml/2007/rp/b7rp90012k (search summary only, accessed 2026-12-25)
- Royal Society of Chemistry, students' difficulties with stoichiometry: https://edu.rsc.org/resources/students-difficulties-with-stoichiometry-beyond-appearances/4017805.article (search summary only, accessed 2026-12-25)

## What was built (Part 6.8)
Formula parsing with brackets, hydrates and charges; molar mass from IUPAC abridged atomic weights; balancing checked and solved; unit conversion; a student's balancing checked line by line. Questions are recognised when written as "balance ...", "molar mass of ..." or "convert ... to ...". Not built: moles from a mass in words, limiting reagent, concentration, naming compounds.

## Optional modules left out
Programming and languages are outside the launch subjects (maths, physics, chemistry) and were not built. Physics diagram helpers are left to the diagram stage, where there is something to draw them with.
