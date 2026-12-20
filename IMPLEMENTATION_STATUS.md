# IRISORA Implementation Status

Last updated: 2026-12-21

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active branch: `improve/irisora-overlay-polish`
- Latest commit: `f7bd52b3ca3c9fab798bdfa877fc99a2d26464eb`
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Existing user-facing capability: floating MediaProjection overlay, scan-area selection, offline translation, optional MyMemory/Gemini online providers, secure Gemini key storage, overlay typography and background settings.
- The image translation studio, reader, and batch workflows are roadmap items, not implemented features.

## Latest verified CI

### Fast validation

- Workflow: Validate and Build Milestone APK
- Run: #220 / ID `50650291385`
- Commit: `f7bd52b3ca3c9fab798bdfa877fc99a2d26464eb`
- Result: **success**
- Job: Fast validation (unit tests) — success.
- Command: `gradle testDebugUnitTest --no-daemon --stacktrace`
- Unit-test source cases: 15 total — six OCR sanitizer, four per-session online-consent policy, and five reading-order policy tests.
- The milestone APK job was correctly skipped for this ordinary push.
- Run: https://github.com/kage049754/Webtoon-Translator/actions/runs/50650291385

### Latest verified APK artifact

- Workflow: Build Debug APK
- Run: #216 / ID `50648516593`
- Commit: `3e29d0c6530e605bdb8d2b812ca24ab537cbbc75`
- Result: success; APK verification and artifact upload completed.
- APK: `app-debug.apk`, 123,325,520 bytes.
- APK SHA-256: `43840b4eccdde632a065ae010b53113c3e44a8cbc5b8f34aefbacb7b12e0e2fc`
- Artifact: `irisora-debug-apk`, ID `17375296948`.
- Artifact ZIP SHA-256: `ab916c2da9e788f0bfbb42cfc41188b76363becfade6637ddaa1b58429988233`.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50648516593
- This artifact predates the latest test-only correction and CI workflow split. A new APK from the latest commit has not yet been produced.

## Verified implementation improvements

- Android 7–9 use the legacy two-argument foreground-service API; Android 10+ use the typed foreground-service API.
- MediaProjection startup closes its ImageReader if virtual-display creation fails.
- Projection stop immediately releases capture resources and clears session overlays.
- Saved-area scans release cropped and full-frame bitmaps across completion, failure, early return, and cancellation.
- The full-screen scan cancellation path releases its captured bitmap before propagating cancellation.
- Online translation is offline by default and requires explicit approval for each active overlay session. Only OCR text is sent through the text-translation path; the screenshot itself is not uploaded by that path. Provider-side processing and retention are disclosed.
- OCR and translation cancellation propagates through recognizers and providers. MyMemory chunk concurrency uses a coroutine-aware semaphore and cancellable retry delays.
- Reading-order sorting is extracted into a pure Kotlin policy and covered by five tests for Japanese right-to-left rows, Korean/webtoon left-to-right order, overlapping row bands, stable empty/single-item behavior, and row direction.
- The reading-order test compilation regression was fixed by explicitly typing the empty input as `List<ReadingOrderItem<String>>`. The corrected unit-test workflow passed on commit `f7bd52b3ca3c9fab798bdfa877fc99a2d26464eb`.

## Audit findings — outstanding

- Fast-mode unchanged-frame detection is not wired into `processBitmap`; `startLiveTranslation` currently has no active call site. Do not claim frame-skip/live translation optimization is implemented.
- The OCR manager currently invokes all four ML Kit script recognizers concurrently in every performance mode. The selected performance mode is not yet meaningfully applied to recognizer selection; latency, memory, and battery behavior need profiling before changing the strategy.
- Rotation, density changes, foldables, overlay geometry/clipping, accessibility, and physical-device behavior remain unverified.
- A full zero-retention audit across cache/files/logs/crash reporting and process-death recovery remains pending. Current source inspection found DataStore use for preferences, API-key configuration, and scan-area coordinates; no persistent comic-page storage path was found in the inspected files. This is not a complete audit.
- No physical Android device runtime test has been recorded in this session.

## Product and privacy decisions

- Translation retention: **zero-retention by default**. One-click translations exist only for the active session; source captures, OCR text, translated text/images, and intermediate artifacts must be purged on completion, cancellation, failure, exit, and startup recovery. No automatic history, library entry, gallery save, backup, or cloud upload.
- Cloud: not required for the default flow. Any online translation must be an explicit per-session opt-in with a clear upload disclosure. Provider-side retention remains subject to provider terms.
- Model storage exception: installed OCR/translation model packs are app resources, not user comic content; their storage footprint must be disclosed and they must be removable. A strict no-residual-storage mode cannot guarantee offline translation unless required models are already available locally.
- Name: IRISORA. Tagline: Stories Beyond Language. Logo direction: simple modern black-and-white.
- Supported content: webtoons, manhwa, manga, manhua, and other illustrated comics.
- Planned capabilities: image translation studio, session-only glossary and OCR correction, ephemeral batch translation, and a reader that does not persist imported comic content or reading history.

## Governance

- `GODHOOD.md` contains the project constitution and reusable batch-first Godhood/ARISE workflow.
- `ARISE.md` contains the execution directive.
- Batch-first development, milestone APK builds, evidence-based verification, and automatic continuation are the default across all current and future projects.
