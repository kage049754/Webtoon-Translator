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

GitHub Actions executes these fixtures on an Android 14 (API 34) Google APIs x86_64 emulator. The Compose accessibility fixture verifies that Image Translation Studio status messages are exposed as polite live-region announcements; PR #37 run #572 passed this assertion on the Android 14 emulator. The same instrumentation suite also verifies overlay grapheme wrapping for combining marks, emoji ZWJ families, regional-indicator flags, variation selectors, skin-tone modifiers, and supplementary Han characters. The workflow enables KVM when available and allows the emulator's software CPU fallback when it is not. Connected-test reports are uploaded for diagnosis. This verifies the configured emulator environment only; physical-device OCR accuracy, vendor-specific behavior, and TalkBack still require separate device testing.

## Offline language catalog and installation validation

- Confirm the model picker includes only language codes available from ML Kit translation and supported by the app's current OCR script recognizers.
- Verify regional Language ID tags (for example, `fr-FR` and `zh-Hans`) normalize to installed model codes, Filipino's `fil` alias resolves to `tl`, and unsupported scripts are not offered.
- Verify the Settings screen obtains downloaded model inventory in one model-manager query and remains cancellable.
- Verify an install is only started by the user's action and requires Wi-Fi; no model installation or online fallback starts automatically.
- Remove a selected model and confirm offline translation reports that the model is missing without requesting network access.
- Physical-device testing should record actual model download sizes, storage use, first-translation latency, warm latency, and peak memory. Do not infer these values from emulator runs.

## Privacy boundary

Fixtures are generated in memory. Do not add real user comic pages, OCR text, or private translation data to test resources, logs, screenshots, or CI artifacts.
