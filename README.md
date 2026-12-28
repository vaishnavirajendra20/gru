# Gru

**Think BETTER. Learn BETTER. Become BETTER.**

Gru is an Android tablet study app with on-device AI, for students aged 12 to 18 (maths, physics and chemistry). You bring your own books and notes, and Gru helps you learn from them.

## Features

- Import PDF, Word, slides, pictures and camera scans, and search across them
- Explain, expand or shorten a highlighted passage, with quotes and page numbers from your file
- Hints before solutions, and a pointer to where your working went wrong
- Tests built from your chapters, with feedback and a testbook
- Mind maps, concept maps and flowcharts
- Handwriting, read only when you ask
- Progress tracking and revision cards
- Works offline with no account; voice input, read aloud, dark mode, high contrast, dyslexia-friendly font

An optional cloud mode uses your own API key. It is off by default.

## Try it

Download the APK from the [latest release](https://github.com/vaishnavirajendra20/gru/releases/latest). Android 8.0 or later, 64-bit.

The AI models are not inside the APK. The app's **AI models** screen lists each file it needs; copy the files to your device and import them there.

Gru has been tested on an emulator and a PC only, not yet on a real tablet.

## Build from source

```powershell
.\gradlew assembleDebug
```

`tools\check.ps1` runs the build, linting, tests, architecture rules and licence report. See [docs/APPLICATION_GUIDE.md](docs/APPLICATION_GUIDE.md) for how the app works.
