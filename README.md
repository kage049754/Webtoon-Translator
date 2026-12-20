# IRISORA

**Stories Beyond Language.**

IRISORA is an Android visual-comic translation app for webtoons, manhwa, manga, manhua, and other image-based comics. It combines on-screen translation with an image translation studio direction, supporting offline-first processing and optional online translation providers.

## Current capabilities

- Floating screen translation overlay using Android MediaProjection.
- ML Kit OCR for Latin, Korean, Japanese, and Chinese scripts.
- On-device translation models for supported source languages.
- Optional online translation providers.
- Configurable scan areas, overlay typography, masking, and appearance.
- Secure storage for the optional Gemini API key.

## Product direction

- **Platforms:** Android first.
- **Formats:** Webtoon, manhwa, manga, manhua, and other graphic storytelling formats.
- **Translation modes:** Floating overlay and image translation studio.
- **Privacy:** Offline-first where practical; online providers remain optional.
- **Quality:** Context-aware translation, OCR correction, glossary, history, batch workflows, export, and a built-in comic reader are roadmap targets.

## Build

The GitHub Actions workflow builds and verifies a debug APK with JDK 17 and Gradle 8.7. See [Actions](https://github.com/kage049754/Webtoon-Translator/actions).

## Project governance

- [GODHOOD.md](GODHOOD.md) — permanent engineering and quality standards.
- [ARISE.md](ARISE.md) — resume and continuous execution protocol.
- [ROADMAP.md](ROADMAP.md) — phased product roadmap.
- [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) — verified progress and outstanding work.

Do not treat a queued workflow, a successful compile without APK verification, or an untested feature as complete.
