# Reader and tutor prototype (throwaway)

Part 1.2, T1.2.2. A small Compose app with fake data and fake AI answers to test the layout of the reader, selection toolbar and tutor panel at three window sizes. It is not part of the product build (own `settings.gradle.kts`) and its code is never reused; the real screens are built in Stage 4 and 5.

Build (from the repository root, with ANDROID_HOME set):
`gradlew.bat -p docs\prototypes\reader-tutor assembleDebug`
APK: `build/outputs/apk/debug/reader-tutor-prototype-debug.apk` (ignored by git).

What it shows: navigation rail (medium, expanded) or bottom bar (compact); tap a paragraph to select it; toolbar Explain, Expand, Shorten, Ask AI, Test, Visualize; tutor panel with Guided hints / Quick answer, a hint ladder, citation chips that scroll the book, an input row.
Known shortcuts: selection is by tapping a paragraph; layouts are the first version, before the changes listed in `docs/ux/UX_SPEC.md` section 12. Screenshots are EMULATOR-ONLY (`screenshots/`).
