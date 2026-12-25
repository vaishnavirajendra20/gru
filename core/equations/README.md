# :core:equations

**Purpose:** Showing equations (plan Part 6.6): KaTeX bundled offline for equations on their own line, symbols in text.

**Public API:** `EquationView` (screens wrap it; core modules do not use Compose).

**Invariants:** The page that draws equations cannot reach the network or files outside the app's assets. LaTeX is
handed to it as data, never as markup or script, with KaTeX's `trust` off.
