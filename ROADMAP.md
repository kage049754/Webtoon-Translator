# IRISORA Roadmap

Status is based on source changes and GitHub Actions evidence. CI success does not replace physical-device testing.

## Completed and CI-verified

- [x] Replace old app label, launcher icon, home-screen title and overlay feedback with IRISORA branding.
- [x] Produce separate `arm64-v8a` and `armeabi-v7a` APKs instead of shipping unused x86/x86_64 native libraries to phones.
- [x] Verify downloaded APKs against CI SHA-256 values.
- [x] Migrate compileSdk/targetSdk to API 36.
- [x] Upgrade the Android/Kotlin/Compose/Gradle toolchain and install SDK 36 in CI.
- [x] Apply edge-to-edge safe drawing insets and keyboard resize behavior.
- [x] Handle MediaProjection captured-content resize callbacks.
- [x] Prevent strong kana/Hangul script evidence from being overridden by a false English prediction.
- [x] Treat Han-only text as ambiguous rather than silently accepting an English prediction.
- [x] Prevent automatic fast OCR from becoming permanently Latin-only; rotate CJK recognizer coverage.
- [x] Add unit tests for language selection and fast recognizer scheduling.
- [x] Tighten dialogue line grouping to reduce accidental joins across neighboring bubbles.
- [x] Preserve Japanese/Chinese line continuity without inserting artificial spaces.

## Next implementation milestones

1. **Text-region quality**
   - Improve speech-bubble boundary detection and separate nearby bubble regions.
   - Detect tall OCR columns as vertical writing and group adjacent columns right-to-left; keep horizontal runs left-to-right.
   - Preserve vertical dialogue order and improve vertical-script region association.
   - Reconstruct bubble backgrounds without damaging nearby artwork.
   - Fit translated text to the original region with safe padding and no overlap.

2. **OCR quality and language coverage**
   - Build a small regression corpus of representative Japanese, Korean, Chinese and Latin-script pages.
   - Compare recognizer outputs, region boxes and selected language.
   - Add new script recognizers only when the installed ML Kit/model actually supports them.
   - Keep uncertain detections as unknown instead of forcing English.

3. **Android runtime validation**
   - Test Android 13–16 screen capture, app-window capture, rotation, resize callbacks and service cancellation.
   - Check notch/status/navigation-bar insets and keyboard behavior.
   - Verify overlays remain aligned on phones and tablets.

4. **Performance and reliability**
   - Measure OCR/translation latency, memory and battery on low-end devices.
   - Preserve cancellation and bounded concurrency.
   - Avoid unnecessary full-frame scans and duplicate translation requests.

## Release gate

Do not mark the Android 16 migration or OCR quality complete for release until physical-device checks cover screen capture, orientation changes, overlay placement and representative multilingual pages. CI builds are necessary but not sufficient.
