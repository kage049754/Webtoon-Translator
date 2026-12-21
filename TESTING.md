# IRISORA Android test guide

## Fast validation

```bash
gradle testDebugUnitTest --no-daemon
gradle assembleDebugAndroidTest --no-daemon
```

The first command runs pure Kotlin/JVM regression tests. The second compiles and packages Android instrumentation tests without requiring a connected device.

## OCR client lifecycle and low-memory mode

- Verify constructing a `TextRecognitionManager` does not eagerly create recognizers.
- Verify the first scan creates only selected clients and never exceeds two concurrent ML Kit requests.
- In Fast mode, verify a page with distinctive Japanese or Korean text retires the unneeded script clients only after in-flight requests release them.
- Verify a page that changes script recreates the needed recognizer through fallback and still returns the expected script text.
- Verify Full coverage retains all four recognizers and legacy saved modes remain Full.
- Measure cold-start latency, warm-scan latency, and peak Java/native memory on physical low-end Android devices. Do not equate lazy creation with a measured improvement without device results.

## Multilingual OCR fixtures

```bash
gradle connectedDebugAndroidTest --no-daemon
```

Connect an Android device or start an emulator first. The instrumentation suite renders Spanish/Latin, Korean/Hangul, Japanese/Kana, and Chinese/Han text into temporary in-memory bitmaps and runs the real ML Kit recognizers. The Chinese Han-only fixture calls ML Kit's Chinese recognizer directly because Han characters overlap with Japanese. Tests do not read, save, upload, or retain comic pages or OCR output.

GitHub Actions executes these fixtures on an Android 14 (API 34) Google APIs x86_64 emulator. The Compose accessibility fixture verifies that Image Translation Studio status messages are exposed as polite live-region announcements; PR #37 run #572 passed this assertion on the Android 14 emulator. The same instrumentation suite also verifies overlay grapheme wrapping for combining marks, emoji ZWJ families, regional-indicator flags, variation selectors, skin-tone modifiers, and supplementary Han characters. The workflow enables KVM when available and allows the emulator's software CPU fallback when it is not. Connected-test reports are uploaded for diagnosis. This verifies the configured emulator environment only; physical-device OCR accuracy, vendor-specific behavior, and TalkBack still require separate device testing.

## Online translation resource-bound tests

JVM tests cover incremental UTF-8 chunk splitting (including CJK text and supplementary emoji code points) and bounded UTF-8 response reading. The MyMemory request path must keep the 450-byte query safety margin, a strict response-size cap, a small concurrency limit, cancellable timeouts, and explicit session consent. Test HTTP 429/5xx, timeouts, cancellation, malformed JSON, empty translations, and oversized responses before changing retry or provider-fallback behavior. Provider availability and quota are external and must not be represented as guaranteed.

## Privacy boundary

Fixtures are generated in memory. Do not add real user comic pages, OCR text, or private translation data to test resources, logs, screenshots, or CI artifacts.
