# Godhood

The goal is a reliable, responsive Android webtoon translator with clear controls and readable overlays.

## Working rules

- Make repository changes through GitHub when the user requests GitHub-only work.
- Do not clone, download, or create a copy of this repository on the user's PC. Use the GitHub connection for reading and editing. Do not use local build tools for this project without a new explicit request.
- Keep changes on a review branch and describe limitations and verification results in the pull request.

## Quality priorities

1. Respect the user's installed offline language models.
2. Keep scan state, cancellation, and screen capture predictable.
3. Make performance modes deliver distinct OCR behavior.
4. Preserve dialogue grouping and fit translated text within the overlay.
5. Keep settings and scan orchestration easy to maintain.
6. Use GitHub Actions for automated checks and APK builds.

## Upgrade status

The current upgrade adds distinct OCR strategies, opt-in live scanning, improved line grouping and text fitting, configurable overlay appearance, a Gemini glossary and clearer scan feedback. It separates the home screen, settings dialog and area selector into their own files. Unit tests and Android lint run in GitHub Actions.

## Remaining validation

Check live capture, rotation, text placement and translation quality on representative Android devices. Verify provider availability and behavior with real language models and API credentials. The GitHub Actions build does not exercise device capture or translation quality.
