# Mathematics (content written for 15-18; the app is now for 12-18, D-124)

Status: draft, written for this project. **No subject teacher has reviewed it** (owner decision, 2026-12-25).
Launch scope: **full verified reasoning** for algebra and arithmetic; best effort for the rest.

## Notation
`+ - × ÷ / ^ √ ( )`, implicit multiplication (`2x`, `3(x+1)`), powers typed `x^2` or `x²`, `π`, `e`, `ln`, `log` (base 10), trigonometry in radians unless the question shows degrees.

## Question types
Solve (linear, quadratic, simultaneous linear), simplify and expand, rearrange a formula, evaluate, differentiate, integrate (polynomials; definite integrals), limits, basic statistics, small matrices.

## Typical mistakes
| Mistake | Example | Step-checker class |
|---|---|---|
| Sign lost on moving or multiplying a term | `2x + 3 = 11` to `2x = 14` | SIGN |
| Bracket multiplied only in part | `3(x + 2)` to `3x + 2` | DISTRIBUTION |
| Term cancelled instead of factor | `(x + 2)/2` to `x` | CANCELLATION |
| Power or root split over a sum | `(x + 1)^2` to `x^2 + 1` | DISTRIBUTION |
| Root lost by dividing by the unknown | `x^2 = 3x` to `x = 3` | LOGIC |
| Number slip | `14 - 6 = 9` | ARITHMETIC |
| Wrong rule or formula | `d/dx x^3 = x^2` | WRONG_FORMULA |

## How it is checked
Exact rational arithmetic for polynomials and fractions of polynomials; an equation is solved and each line is tested against the solutions. Functions such as `sin` and `ln` are compared at many points, which shows disagreement surely and agreement only very likely, so results say which method was used. Proofs, geometry arguments and word problems are **not** verified.

## Hint ladder variations
Ask what is unknown, then which form the equation has, then the first move only; never the root before level 5.

## Test formats
Short numeric answer, worked solution with method marks, multiple choice, "find the wrong step".

## Source-document features
Display equations, numbered examples, answer lists at the end of chapters, definitions and theorems.

## Sources
- IES What Works Clearinghouse, *Teaching Strategies for Improving Algebra Knowledge in Middle and High School Students* (2015): https://ies.ed.gov/ncee/wwc/PracticeGuide/20 (accessed 2026-12-25)
- Booth and others, on persistent algebra errors (negative signs, equals sign), ERIC EJ1059995: https://files.eric.ed.gov/fulltext/EJ1059995.pdf (search summary only, accessed 2026-12-25)
