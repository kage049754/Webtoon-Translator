# IRISORA

**Stories Beyond Language.**

IRISORA is an Android visual-comic translation app for webtoons, manhwa, manga, manhua, and other image-based comics. It provides a floating on-screen translation overlay and a zero-retention Image Translation Studio. The studio supports in-memory single-image import, ZIP/CBZ page navigation and sequential ephemeral batch translation, session-only local-folder browsing through the Storage Access Framework, OCR-aligned overlays, crop, zoom/pan, manual OCR correction, per-bubble re-translation, and preferred terminology.

## Current capabilities

- Floating screen translation overlay using Android MediaProjection.
- Image Translation Studio with single-image import, ZIP/CBZ page navigation, sequential session-only batch translation, and nested local-folder browsing.
- ML Kit OCR for Latin, Korean, Japanese, Chinese, and Devanagari scripts, with Hindi included in the offline source-language catalog and bounded recognizer concurrency.
- On-device translation models for supported source languages.
- Offline translation is the default and uses explicitly installed on-device language models; model installs are user-triggered and Wi-Fi-only.
- Optional online translation uses MyMemory by default without an API key; Gemini remains optional and requires a user-provided key. Online text submission requires explicit per-session approval and remains subject to provider availability, quotas, and terms.
- Configurable scan areas, overlay typography, masking, and appearance.
- MediaProjection capture resize handling for display rotation/density and captured-app-window size changes.
- Screen-reader summary and polite accessibility updates for translated overlay content.
- Secure storage for the optional Gemini API key.
- Lazy OCR recognizer creation with bounded two-request concurrency; Fast mode is the new-install default and optimizes Japanese/Korean after distinctive script detection. Devanagari retains full recognizer coverage until a reliable pre-OCR mixed-script classifier exists. Full coverage remains selectable.

## Product direction

- **Platforms:** Android first.
- **Formats:** Webtoon, manhwa, manga, manhua, and other graphic storytelling formats.
- **Translation modes:** Floating overlay and Image Translation Studio, including ephemeral multi-page ZIP/CBZ batch translation (implemented). A dedicated reader/library with saved reading progress remains planned.
- **Privacy:** Zero-retention by default. Source captures, OCR text, translated output, and intermediate page data are session-only. No automatic history, gallery save, library, or cloud upload. Online translation sends OCR text only after explicit approval; provider retention remains subject to provider terms.
- **Quality roadmap:** Texture-aware inpainting, further vertical/mixed-script typesetting, contextual translation, physical-device reliability/performance validation, and a dedicated zero-retention reader experience.

## Build and verification

- The current CI instrumentation target is an Android 16/API 36 emulator. Run #1154 passed 45 instrumentation tests; synthetic multilingual OCR timings are recorded in `ROADMAP.md` and `IMPLEMENTATION_STATUS.md`. This is emulator evidence, not physical-device profiling.

- Normal pushes and pull requests run unit tests and a static zero-retention source guard.
- A milestone debug APK is built on manual workflow dispatch, a `v*` version tag, or a milestone commit whose message contains `[build-apk]`.
- The APK job verifies the output file, records its SHA-256, and uploads the artifact.
- A secret-backed ARM64 release workflow is documented in [RELEASE.md](RELEASE.md); CI debug-signed phone APKs remain test builds.
- See [GitHub Actions](https://github.com/kage049754/Webtoon-Translator/actions) and [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) for verified results.

## Project governance

- [GODHOOD.md](GODHOOD.md) — permanent engineering and quality standards, including the reusable batch-first workflow.
- [ARISE.md](ARISE.md) — resume and continuous execution protocol.
- [ROADMAP.md](ROADMAP.md) — phased product roadmap.
- [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) — verified progress and outstanding work.

Do not treat a queued workflow, a successful compile without APK verification, or an untested feature as complete.
