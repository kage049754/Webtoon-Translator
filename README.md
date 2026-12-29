# IRISORA — Stories Beyond Language

An Android app that reads text from the screen and displays translations over the original content. Use it with a webtoon, manga reader or browser.

## Features

- Korean, Japanese, Chinese and Latin text recognition through ML Kit, with script-aware language selection
- Offline translation into English using language models installed in Settings
- Online translation through MyMemory or Gemini, with a free fallback
- Manual scans, optional live refresh and a saved scan area
- Adjustable overlay text, background and opacity
- A glossary for consistent names and terms when using Gemini

## Getting started

1. Download the ARM APK matching your phone: `arm64-v8a` for most modern Android phones, or `armeabi-v7a` for 32-bit ARM devices.
2. Install the APK and open IRISORA.
3. For offline use, install the source language model in Settings. Models are never downloaded automatically when the overlay starts.
4. Tap **Start Overlay** and grant display over other apps and screen capture permissions.
5. Open your reader and tap the floating search button. Tap stop to cancel a running scan or clear the overlay. Hold the floating button for three seconds to close the service.

For Gemini, enter your own API key and an available model ID in Settings, then select Gemini in the online engine menu. The glossary accepts one `source = translation` pair per line. Online modes send recognized text to the selected translation provider.

## Build and checks

The project uses JDK 17, Android SDK 36, Android Gradle Plugin 8.13.2, Kotlin 2.3.20, Compose BOM 2026.04.01 and Gradle 8.14.9. GitHub Actions installs the Android 16 SDK, runs unit tests and Android lint, then builds and verifies the ARM debug APKs on pushes. It creates separate ARM APKs to avoid including unused desktop CPU libraries in phone downloads.

The repository can be built with an installed Gradle 8.14.9 using `gradle testDebugUnitTest lintDebug assembleDebug`. The app supports Android 7.0 and later.

## Behavior and limitations

OCR and translation accuracy depend on image quality and language detection. Han characters alone can be ambiguous between Chinese and Japanese. Live scanning rescans changed regions where possible, periodically refreshes the full selected area, and may briefly hide the overlay during capture. Some apps prevent screen capture. Android may offer app-only capture, whose coordinate behavior can vary by device.

## Project layout

- `MainActivity` handles permission and service startup.
- `HomeScreen` and `SettingsDialog` provide the Compose interface.
- `ocr/` contains recognition and translation providers.
- `service/` manages screen capture, scanning and overlay drawing.
- `util/` contains preferences and reusable text helpers.

See [GODHOOD.md](GODHOOD.md) for project goals and working rules.
