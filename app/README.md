# :app

**Purpose:** application shell: Hilt root, navigation host, theme and adaptive window handling. Binds `ai/*` implementations to `core/ai-api` interfaces by DI as they appear.

**Public API:** none (application module).

**Invariants:** no INTERNET permission by default; release builds are minified and signed only with the owner's local `keystore.properties` (git-ignored).
