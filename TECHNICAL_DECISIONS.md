# Technical Decisions

## Android identity and compatibility

- Display name: IRISORA.
- Package/application ID remains `com.claude.webtoontranslator` to preserve package identity.
- Minimum SDK: API 24.
- Compile SDK and target SDK: API 36.
- Toolchain: JDK 17, AGP 8.13.2, Kotlin 2.3.20, Compose BOM 2026.04.01, Gradle 8.14.9.

## APK distribution

- CI creates separate ARM64 and ARMv7 debug APKs.
- x86 and x86_64 native libraries are excluded from phone-specific packages.
- Keep the universal baseline for comparison only; do not publish it as the preferred phone download.
- CI APKs are debug-signed and are not a production release.

## OCR and language selection

- ML Kit recognizers currently used: Latin, Korean, Japanese and Chinese.
- Kana and Hangul script evidence override an incorrect Latin language-ID result.
- Han-only text is ambiguous. Accept a Chinese/Japanese ML Kit identification; do not force an English result when the script is Han.
- Automatic fast mode rotates CJK recognizers and periodically runs all recognizers.
- Dialogue line grouping requires stronger overlap and alignment; CJK line text is concatenated without artificial spaces.
- Explicit source-language selection takes precedence over automatic detection.

## Screen capture

- The app uses a MediaProjection foreground service.
- API 36 handling includes edge-to-edge safe drawing insets, keyboard resize behavior and captured-content resize callbacks.
- Physical-device verification is still required for app-window capture, orientation changes and overlay coordinate mapping.
