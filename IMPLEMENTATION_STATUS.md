# IRISORA Implementation Status

Last updated: 2026-12-20

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active baseline branch: development/webtoon-studio-roadmap
- Baseline commit: e8092075e46e6c0caae4cb327a9d99efa59b58cd
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Existing features observed: floating MediaProjection overlay, scan-area selection, offline translation, MyMemory/Gemini online provider paths, secure Gemini key storage, overlay typography and background settings.

## Verified CI baseline

- Workflow: Build Debug APK
- Run: #161
- Run ID: 50641331986
- Commit: e8092075e46e6c0caae4cb327a9d99efa59b58cd
- Result: success
- Build, APK verification, and artifact upload steps all completed successfully.
- Artifact: webtoon-translator-debug-apk
- Artifact ID: 17372581142
- Size: 61,868,334 bytes
- SHA-256: 3261b60105f4ad1e8ef3074ae93f3dfdfe184b07bd91090482272d17cc6c5270
- Runtime testing on a physical Android device: not yet verified in this session.

## Latest verified overlay-branch CI

- Branch: `improve/irisora-overlay-polish`
- Commit: `2e6416dd25cadfeb7a7d2023dca2c9360d4f0063`
- Workflow run: #215 / ID `50648069108`
- Result: success; unit tests, APK verification, artifact upload, and cleanup all completed.
- Command: `gradle clean testDebugUnitTest assembleDebug --no-daemon --stacktrace`
- Unit tests: ten cases — six OCR sanitizer tests and four per-session online-consent policy tests.
- APK: `app-debug.apk`, 123,325,520 bytes (118 MiB).
- APK SHA-256: `0e7b4f4dbe4fb05e1bc4d65550b0a1be320b236c53bb82afce533ebc283d1a48`
- Artifact: `irisora-debug-apk`, ID `17374699112`, 61,878,480 bytes.
- Artifact ZIP SHA-256: `04e2cf26288e29793290173e600d59601329788b03bca902dcca43423d759f7f`
- Verification: downloaded the artifact and independently hashed the contained APK; it exactly matches the workflow output.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50648069108/artifacts/17374699112
- Physical-device runtime testing: not yet verified.

## Verified implementation improvements

- Android 7–9 now use the legacy two-argument foreground-service API; Android 10+ use the typed foreground-service API.
- MediaProjection startup closes its ImageReader if virtual-display creation fails.
- Projection stop immediately releases capture resources and clears session overlays.
- Saved-area scans release cropped and full-frame bitmaps across completion, failure, early return, and cancellation.
- Online translation is offline by default and requires explicit approval for each active overlay session. Only OCR text is sent; the screenshot is not sent through the text-translation path. Provider-side processing/retention is disclosed.
- OCR and translation cancellation now propagates through recognizers and providers. MyMemory chunk concurrency uses a coroutine-aware semaphore and cancellable retry delays.

## Audit findings — outstanding

- The manual full-screen scan cancellation branch still needs to release its captured bitmap before rethrowing cancellation; this is the next cleanup patch.
- Fast-mode copy claims unchanged-frame OCR skipping, but `detectChangedRegion` is not wired into `processBitmap`, and `startLiveTranslation` has no active call site. Do not treat frame-skip optimization as implemented.
- Rotation, density changes, foldables, overlay geometry/clipping, accessibility, and physical-device behavior remain unverified.
- A full zero-retention audit across cache/files/logs/crash reporting and process-death recovery remains pending.

## Product decisions

- Translation retention: **zero-retention by default**. One-click translations exist only for the active session; source captures, OCR text, translated text/images, and intermediate artifacts must be purged on completion, cancellation, failure, exit, and startup recovery. No automatic history, library entry, gallery save, backup, or cloud upload.
- Cloud: not required for the default flow. Any online translation must be an explicit per-session opt-in with a clear upload disclosure.
- Model storage exception: installed OCR/translation model packs are app resources, not user comic content; their storage footprint must be disclosed and they must be removable. A truly zero-residual-storage mode cannot simultaneously guarantee offline translation unless the required models are already supplied by the platform or fetched online transiently.

- Name: IRISORA
- Tagline: Stories Beyond Language.
- Logo: simple modern black-and-white.
- Supported content category: webtoons, manhwa, manga, manhua, and other illustrated comics.
- Experience: floating overlay plus image translation studio.
- Privacy: zero-retention content handling is mandatory; online providers remain optional and must be explicitly disclosed before upload.
- Planned capabilities: advanced background restoration, session-only glossary and OCR correction, ephemeral batch translation, and an optional reader that does not persist imported comic content or reading history.

## Latest privacy implementation (commit series through 78d3c1a)

- Removed in-memory translation-result caches that could retain recognized comic text beyond a single request.
- Removed automatic offline translation model downloads when the floating overlay starts; model installation must be deliberate.
- Disabled Android Auto Backup for app-private data.
- These changes do not prove full zero-retention. Temporary bitmap release paths, cache directories, logs, crash reporting, and provider retention still require audit and tests.

## Current work

- GODHOOD and ARISE governance documents: established on the branding foundation branch.
- Zero-retention behavior: requirement recorded in GODHOOD and roadmap. Initial code changes remove process-local OCR/translation result caches, stop automatic offline model downloads at overlay startup, and disable Android app-data backup. Full capture/bitmap lifecycle audit, disk/cache/log verification, and runtime tests remain pending.
- IRISORA branding integration: in progress.
- Detailed source audit and zero-retention implementation audit: pending.
