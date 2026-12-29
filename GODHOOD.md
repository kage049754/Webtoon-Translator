# Godhood

The goal is a reliable, responsive Android webtoon translator with clear controls and readable overlays, branded as **IRISORA — Stories Beyond Language**.

## Working rules

- Make repository changes through GitHub when the user requests GitHub-only work.
- Do not clone, download, or create a copy of this repository on the user's PC. Use the GitHub connection for reading and editing. Do not use local build tools for this project without a new explicit request.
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
7. Use GitHub Actions for automated checks and APK builds.

## Upgrade status

The current upgrade adds distinct OCR strategies, opt-in live scanning, improved line grouping and text fitting, configurable overlay appearance, a Gemini glossary and clearer scan feedback. It separates the home screen, settings dialog and area selector into their own files. Unit tests and Android lint run in GitHub Actions.

## Remaining validation

Check live capture, rotation, text placement and translation quality on representative Android devices. Verify provider availability and behavior with real language models and API credentials. The GitHub Actions build does not exercise device capture or translation quality.

## Latest round

Live scans now reuse unchanged overlays and rescan the changed region when it is small enough. Periodic full scans recover changes missed by sampling. The floating stop button can cancel an active scan. Frame comparison has unit tests.

Next priorities include device validation of capture and rotation, better bubble boundaries, and translation quality measurements.

### IRISORA branding correction

The previous debug APK was built from source that still declared the installed app name as "Webtoon Translator" and used the original generic purple speech-bubble launcher artwork. This round replaces the app label, notification identity and both adaptive and legacy launcher artwork with a monochrome IRISORA identity. Build and inspect the new APK before distributing it. Android may retain the previous launcher icon cache until the app is reinstalled or the launcher refreshes.

### Translation text handling

The next round replaces byte splitting with a Unicode aware splitter and preserves appropriate spacing when joining translated chunks. Tests cover multilingual text and emoji boundaries.

### Bubble grouping

The next round makes line grouping more conservative about spacing, alignment and text size. Geometry rules have unit tests. Vertical text and actual bubble boundaries remain areas for device evaluation.

### Source language control

The source language can be set explicitly when automatic detection is uncertain. The selection guides fast OCR and offline and MyMemory translation. Automatic detection remains the default.

### Display changes

The next round resizes the existing virtual display when the device display changes. It clears stale overlays and cancels active scans before resizing. Device validation remains necessary for rotation and app-only capture.

### Scan planning

Changed-region expansion is now a separate, unit tested planner. It preserves complete intersecting bubbles and falls back to a full scan for large changes.

### Gemini model selection

The Gemini model ID is now configurable in Settings. The source language hint also reaches Gemini. Model availability depends on the user's provider account.

### Translation fallback

Missing Gemini results now use the free fallback concurrently, subject to its request limit. This reduces delays on partially translated pages.

### Multilingual typesetting

Overlay text now uses Android StaticLayout for shaping, bidirectional text and line breaking. Fitted layouts are cached, with an ellipsis fallback for text that cannot fit at the minimum size. Font fitting has unit tests.

### Offline translation concurrency

Translator clients are created once per language, model checks are coordinated per language, and concurrent on-device translation tasks are bounded. Cancellation propagates through model checks.

### Translation memory

Translation caches now evict the least recently used entry and preserve source text case. Unit tests cover eviction, clearing and case distinctions.

### OCR candidate selection

Overlapping OCR candidates are ranked using their recognizer's script match, text quality and an explicit source language preference. Unit tests cover script mismatches and noise.

### Capture memory reuse

Screen capture reuses its packed pixel buffer across frames and coordinates buffer access with display resizing and shutdown. Device profiling remains necessary to measure memory use.

### Translation response formatting

The free translation provider's HTML entities are decoded once before rendering, including numeric Unicode entities. Unit tests cover malformed and nested entities.
