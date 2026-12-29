# Godhood

The goal is a reliable, responsive Android webtoon translator with clear controls and readable overlays, branded as **IRISORA — Stories Beyond Language**.

## Working rules

- Make repository changes through GitHub when the user requests GitHub-only work.
- Do not clone, download, or create a copy of this repository on the user's PC. Use the GitHub connection and GitHub Actions.
- Keep changes on a review branch and describe limitations and verification results in the pull request.

## Continuous improvement rule

When the user says **arise**, continue through successive improvement rounds during the active session. After each upgrade, inspect the results, identify the next meaningful improvement, implement it on GitHub, and check GitHub Actions. Update this document with progress and remaining work. Continue until the user stops the work or no meaningful authorized improvement remains.

## Quality priorities

1. Respect the user's installed offline language models.
2. Keep scan state, cancellation, and screen capture predictable.
3. Make performance modes deliver distinct OCR behavior.
4. Preserve dialogue grouping and fit translated text within the overlay.
5. Keep settings and scan orchestration easy to maintain.
6. Keep the installed app name, launcher identity and visible product branding consistent with IRISORA.
7. Keep APK downloads appropriate to device architecture and reduce unnecessary package size.
8. Use GitHub Actions for automated checks and APK builds.

## Upgrade status

The current upgrade adds distinct OCR strategies, opt-in live scanning, improved line grouping and text fitting, configurable overlay appearance, a Gemini glossary and clearer scan feedback. It separates the home screen, settings dialog and area selector into their own files. Unit tests and Android lint run in GitHub Actions.

## Verified branding round — 2026-12-29

- Updated the installed app label, notification identity, adaptive launcher icon and legacy launcher icon to IRISORA.
- GitHub Actions run [52528564248](https://github.com/kage049754/Webtoon-Translator/actions/runs/52528564248) passed unit tests, Android lint, debug APK assembly, APK existence/checksum verification and artifact upload.
- The verified universal debug APK was 118 MiB on disk. Its contents showed large native ML Kit translation/OCR libraries duplicated for four ABIs (armeabi-v7a, arm64-v8a, x86 and x86_64).
- The APK SHA-256 from the build log was `c7539419006da5b0f8515542e9d7fdfa9a6b3b20b6ce945955e1c555cebc17ac`; the downloaded APK matched it. APK string resources included IRISORA identity.
- Physical-device installation and launcher-cache refresh are not verified. Reinstall the updated app to refresh a previously cached launcher icon.

## Verified APK size reduction round — 2026-12-29

- GitHub Actions run [52529862875](https://github.com/kage049754/Webtoon-Translator/actions/runs/52529862875) (run #1211) passed unit tests, Android lint, ARM APK assembly, explicit file checks, SHA-256 verification and artifact upload.
- ARM64 APK: 43,753,524 bytes (about 41.7 MiB), SHA-256 `56a7577f9029b630b8afa0ee0ed7e56ee24c474e5d1597355568f9f80c5053bf`.
- ARMv7 APK: 34,299,084 bytes (about 32.7 MiB), SHA-256 `e482765413e1664a518b985f51dae35d0e9fe003054bf1e13282be4ed7d51dc2`.
- Compared with the 123,359,163-byte (about 117.6 MiB) universal APK, the ARM64 download is about 64.5% smaller and the ARMv7 download about 72.2% smaller.
- The downloaded artifact ZIP was extracted and both APKs matched the build-log SHA-256 values. Each APK contains only its matching ARM native library directory and includes IRISORA branding strings.
- Artifact: [irisora-arm-debug-apks](https://github.com/kage049754/Webtoon-Translator/actions/runs/52529862875/artifacts/18146903971).
- Physical-device installation remains unverified.

## Verified in-app branding round — 2026-12-29

- Replaced the home screen's old "Webtoon Translator" heading with IRISORA and the "Stories Beyond Language" tagline.
- Replaced the Japanese-character placeholder with the actual monochrome IRISORA launcher mark.
- Updated the overlay close feedback to say IRISORA.
- GitHub Actions run [52530544120](https://github.com/kage049754/Webtoon-Translator/actions/runs/52530544120) (run #1214) passed unit tests, Android lint, ARM APK assembly, file verification and artifact upload.
- Downloaded the artifact and verified both APK SHA-256 values: ARM64 `1e910e88c56fb4cc532e606c3654dd32f7c91e5978173987a8892f6206f8d618`; ARMv7 `c720db7e8ee24aa1b8c7e3f1729eaa4477657fae48ef4c0eb130c897bd10ceca`.
- Inspected both APKs: each contains only its intended ARM ABI libraries; the app resources contain IRISORA branding and no remaining visible "Webtoon Translator" or Japanese-character placeholder strings.
- An intermediate commit's old workflow failed because it still expected the former universal `app-debug.apk` after ABI splitting. The workflow was updated to check both architecture-specific output names; the final HEAD build above passed.
- Physical-device installation and visual launcher verification remain unverified.

## Android 16/API 36 migration — verified in CI

- Compile SDK and target SDK are 36.
- Toolchain: Android Gradle Plugin 8.13.2, Kotlin 2.3.20, Compose BOM 2026.04.01, Gradle 8.14.9, JDK 17.
- Activity uses edge-to-edge with safe-drawing insets; the main activity uses adjustResize for keyboard handling.
- MediaProjection now handles captured-content resize callbacks and avoids fighting those resizes with physical-display metrics.
- GitHub Actions run [52533417542](https://github.com/kage049754/Webtoon-Translator/actions/runs/52533417542) (run #1221) passed unit tests, lint, ARM APK builds, verification and artifact upload.
- The current OCR regression round [52534766064](https://github.com/kage049754/Webtoon-Translator/actions/runs/52534766064) (run #1222) also passed all checks after adding the language/recognizer policies below.
- CI verifies build compatibility, not physical-device behavior. Screen capture, rotation, insets, overlay placement and Android 16 lifecycle still require device tests.

## OCR language-selection round — verified in CI

- Strong kana and Hangul evidence now overrides an incorrect ML Kit Latin/English prediction.
- Han-only text is treated as ambiguous: only an ML Kit Chinese/Japanese result is accepted; an English guess no longer silently wins.
- Automatic fast mode no longer locks to Latin-only recognition after an English frame. It rotates a second CJK recognizer and keeps periodic full-recognizer scans.
- Added pure unit tests for language selection and recognizer scheduling. CI run #1222 passed unit tests and Android lint.
- Line grouping now applies stricter overlap/center alignment and vertical-gap thresholds to reduce accidental merging of adjacent bubbles.
- Japanese and Chinese OCR lines are joined without artificial spaces; Korean and Latin line joins retain word separators.
- CI run [52537101465](https://github.com/kage049754/Webtoon-Translator/actions/runs/52537101465) (run #1224) verified line grouping; run #1225 [52538152109](https://github.com/kage049754/Webtoon-Translator/actions/runs/52538152109) verified CJK joining. Both passed unit tests, lint and ARM APK builds.
- These are detection-policy safeguards, not proof of end-to-end OCR accuracy. Representative page and device testing remains required.

## Latest functional improvements

Live scans now reuse unchanged overlays and rescan the changed region when it is small enough. Periodic full scans recover changes missed by sampling. The floating stop button can cancel an active scan. Frame comparison has unit tests.

The codebase also includes Unicode-aware translation chunking, conservative dialogue line grouping, source-language hints, display-change handling, changed-region scan planning, configurable Gemini model selection, translation fallback, multilingual StaticLayout typesetting, bounded offline translation concurrency, translation memory, OCR candidate scoring, capture buffer reuse and HTML entity decoding. Unit tests cover several pure policy/helper components. Device validation remains necessary.

## Next engineering priorities

1. Improve bubble-boundary detection, dialogue grouping and text replacement on representative manga/webtoon pages.
2. Validate screen capture, rotation, app-window resize callbacks and overlay placement on physical Android 13–16 devices.
3. Profile OCR and translation latency/memory on low-end phones and tablets.
4. Expand script coverage only where a real recognizer/model is available and add regression samples for every reported language bug.
