# IRISORA Android test guide

## Fast validation

```bash
gradle testDebugUnitTest --no-daemon
gradle assembleDebugAndroidTest --no-daemon
```

The first command runs pure Kotlin/JVM regression tests. The second compiles and packages Android instrumentation tests without requiring a connected device.

## Multilingual OCR fixtures

```bash
gradle connectedDebugAndroidTest --no-daemon
```

Connect an Android device or start an emulator first. The instrumentation suite renders Spanish/Latin, Korean/Hangul, Japanese/Kana, and Chinese/Han text into temporary in-memory bitmaps and runs the real ML Kit recognizers. The Chinese Han-only fixture calls ML Kit's Chinese recognizer directly because Han characters overlap with Japanese. Tests do not read, save, upload, or retain comic pages or OCR output.

GitHub Actions executes these fixtures on an Android 14 (API 34) Google APIs x86_64 emulator. The same instrumentation suite also verifies overlay grapheme wrapping for combining marks, emoji ZWJ families, regional-indicator flags, variation selectors, skin-tone modifiers, and supplementary Han characters. The workflow enables KVM when available and allows the emulator's software CPU fallback when it is not. Connected-test reports are uploaded for diagnosis. This verifies the configured emulator environment only; physical-device OCR accuracy, vendor-specific behavior, and TalkBack still require separate device testing.

## Archive reader safety tests

The ZIP/CBZ archive reader is designed to stream metadata and page bytes without extracting files. Its JVM tests use synthetic in-memory ZIP fixtures and cover duplicate entry names, supported image signatures, archive ordering, compressed and expanded size limits, entry/page-count limits, and oversized entries both before and after the selected page. These tests do not contain user comic content. Do not treat the archive reader as a user-facing feature until picker and reader integration is implemented and verified.

## Offline and online behavior checks

- Confirm offline mode remains usable with network access disabled and an installed model for the selected source language.
- Confirm a missing offline model produces a clear install-required state and does not silently download or switch to online.
- Confirm model download/removal is user initiated and the UI communicates that model packs consume device storage.
- Confirm online translation cannot start until per-session consent is granted; verify only OCR text is sent, never the captured screenshot through the text-translation path.
- Exercise network loss, DNS failure, timeouts, HTTP 429/5xx, cancellation, and provider responses that exceed configured size limits. Verify cancellation stops active requests and clears session results.
- Record actual cold/warm OCR and translation latency, peak Java/native memory, CPU, and battery on representative low-end physical Android devices. Emulator measurements are not substitutes for device measurements.

## Privacy boundary

Fixtures are generated in memory. Do not add real user comic pages, OCR text, or private translation data to test resources, logs, screenshots, or CI artifacts.
