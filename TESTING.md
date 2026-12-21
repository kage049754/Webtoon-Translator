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

Connect an Android device or start an emulator first. The instrumentation suite renders Spanish/Latin, Korean/Hangul, Japanese/Kana, and Chinese/Han text into temporary in-memory bitmaps and runs the real ML Kit recognizers. It does not read, save, upload, or retain comic pages or OCR output.

CI executes the instrumentation suite on an Android 14 (API 34) Google APIs emulator using the pinned ReactiveCircus Android Emulator Runner. The workflow enables KVM when the hosted runner exposes it and sets ANDROID_I_WANT_MY_TCG=yes when KVM is unavailable, allowing the emulator's supported software-CPU fallback. The job has a longer emulator boot timeout and uploads connected-test reports so failures can be diagnosed. This verifies emulator behavior only; record a separate physical-device run before claiming device-specific compatibility.
