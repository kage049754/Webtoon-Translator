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
- Source commit: `34dd0cff61e57686ba9deddc01527acdadf9ff30`
- Verification documentation commit: `72610acf6bf7c9741aba375dae003705f2062933`
- Workflow run: #208 / ID `50646199550`
- Result: success; all workflow steps completed.
- Command: `gradle clean testDebugUnitTest assembleDebug --no-daemon --stacktrace`
- Unit tests: six `OcrTextSanitizerTest` cases executed successfully before APK verification.
- APK: `app-debug.apk`, 123,309,136 bytes (118 MiB).
- APK SHA-256: `e4c9e1ce067cb3b61fbdb03f163f31d097180df8d7538740eeaff3a0c3bbecfd`
- Artifact: `irisora-debug-apk`, ID `17373853944`, 61,868,745 bytes.
- Artifact ZIP SHA-256: `00248771bfec7a1384db9dc56e9f760d0e2c8b5245b30d94fa5a9c84b81f0cbf`
- Verification: downloaded the uploaded ZIP and independently hashed the contained APK; it exactly matches the workflow SHA-256.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50646199550/artifacts/17373853944
- Physical-device runtime testing: not yet verified.

## Audit findings — outstanding

- The app declares `minSdk 24`, but `OverlayService.onStartCommand` calls the three-argument `Service.startForeground` overload without an API 29 guard. This needs a legacy two-argument path for Android 7–9.
- `ScreenCaptureManager.start()` assigns an `ImageReader` before creating the virtual display; if virtual-display creation throws, the reader can be leaked because the service has not yet retained the manager.
- The saved-area immediate-scan path has early-return/exception paths that need a guaranteed bitmap cleanup audit.
- The Fast-mode UI claims unchanged frames skip OCR, but `detectChangedRegion` is not currently used by `processBitmap`; the behavior description is not yet backed by implementation.
- Per-session online-translation consent exists on branch `privacy/per-session-online-consent`, but is not yet integrated into this active overlay branch. Online upload must remain explicitly opt-in before release.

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
