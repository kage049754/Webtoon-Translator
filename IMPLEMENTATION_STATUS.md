# IRISORA Implementation Status

Last updated: 2026-12-21

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active development branch: `improve/irisora-overlay-polish`; focused changes are validated on PR branches before merge.
- Latest merged implementation commit: `4fcef527c8fb59acd4c0f2b03721d24adcbd7fc5` (offline model cancellation fix via PR #4; Japanese OCR script detection via PR #3; capture teardown via PR #2). Architecture documentation commit: `623f5e637c0ccaa3d3b6e5615ea31f04f798211c`.
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Implemented user-facing capability: floating MediaProjection overlay, scan-area selection, offline translation, optional MyMemory/Gemini online providers, secure Gemini key storage, overlay typography and background settings.
- The image translation studio, reader, and batch workflows are roadmap items, not implemented features.

## Latest verified CI

### Fast validation

- Latest code validation before the model-cancellation merge: run #262 / ID `50691611787`; the active branch was independently validated at run #266 / ID `50691864218` after PR #3 merged.
- Commit: `87bdb0f4e88cbe01c5cbed1227ee7551376adb3d` on `fix/irisora-script-detection` (PR #3 merged).
- Result: **success** — unit tests and zero-retention source guard both passed.
- Command: `gradle testDebugUnitTest --no-daemon --stacktrace`; output: `BUILD SUCCESSFUL in 1m 34s`.
- Guard output: 17 production Kotlin files and 20 reviewed DataStore settings keys scanned; no prohibited page-content persistence or logging APIs detected.
- The milestone APK job was skipped; no APK was produced by this run.
- Run: https://github.com/kage049754/Webtoon-Translator/actions/runs/50691455246

Latest documentation validation:
- Run #270 / ID `50692248991`, commit `bc2f3110bdeae45020c4275f0543bb75fd671a85` on `docs/irisora-architecture-main` (PR #5 merged).
- Result: **success** — unit tests and zero-retention source guard passed.
- Build output: `BUILD SUCCESSFUL in 1m 20s`.
- Guard output: 16 production Kotlin files and 20 reviewed settings keys scanned; no prohibited page-content persistence or logging APIs detected.
- The milestone APK job was skipped.
- Run: https://github.com/kage049754/Webtoon-Translator/actions/runs/50692248991

Latest merged-code validation:
- Run #269 / ID `50692091001`, commit `4fcef527c8fb59acd4c0f2b03721d24adcbd7fc5`.
- Result: **success** — unit tests and zero-retention source guard passed.
- Build output: `BUILD SUCCESSFUL in 1m 33s`.
- Guard output: 18 production Kotlin files and 20 reviewed settings keys scanned; no prohibited page-content persistence or logging APIs detected.
- Run: https://github.com/kage049754/Webtoon-Translator/actions/runs/50692091001

Latest offline-model cancellation validation:
- Run #262 / ID `50691611787`, commit `c5a816f32674132c4f690f8b86923a22e73b3beb` on `fix/irisora-model-download-cancellation` (PR #4 merged).
- Result: **success** — unit tests and zero-retention source guard passed.
- Command: `gradle testDebugUnitTest --no-daemon --stacktrace`; output: `BUILD SUCCESSFUL in 1m 44s`.
- Guard output: 17 production Kotlin files and 20 reviewed DataStore settings keys scanned; no prohibited page-content persistence or logging APIs detected.
- The milestone APK job was skipped.
- Run: https://github.com/kage049754/Webtoon-Translator/actions/runs/50691611787

Earlier capture teardown validation:
- Run #248 / ID `50691056057`, commit `6726084763976bd80fa2941cea387c502aefadb0`.
- Result: **success** — unit tests and zero-retention source guard passed.

### Latest verified APK artifact

- Workflow: Validate and Build Milestone APK
- Run: #228 / ID `50652030621`
- Commit: `7aeee3f62f4431092b192da5ec27bc658ebe267c`
- Result: success; unit tests, APK assembly, APK verification, and artifact upload all completed.
- APK: `app-debug.apk`, 123,325,520 bytes (118 MiB).
- APK SHA-256: `ac61ec8118e957c97cb5bd896a0cc2c4ee1eedd2197a8c49f35b9372579460f3`.
- Artifact: `irisora-debug-apk`, ID `17376926888`, 61,872,174 bytes.
- Artifact ZIP SHA-256: `005626ef6989ffc313748c73e4b2c054ff5af76b998125febd4a8018cb26bbf3`.
- Verification: downloaded the ZIP, extracted `app-debug.apk`, and independently confirmed its SHA-256 matches the workflow output.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50652030621/artifacts/17376926888
- Physical-device installation and runtime behavior remain unverified.

## Verified implementation improvements

- Android 7–9 use the legacy two-argument foreground-service API; Android 10+ use the typed foreground-service API.
- MediaProjection startup closes its ImageReader if virtual-display creation fails.
- Projection stop immediately releases capture resources and clears session overlays.
- Saved-area scans release cropped and full-frame bitmaps across completion, failure, early return, and cancellation.
- The full-screen scan cancellation path releases its captured bitmap before propagating cancellation.
- Online translation is offline by default and requires explicit approval for each active overlay session. Only OCR text is sent through the text-translation path; the screenshot itself is not uploaded by that path. Provider-side processing and retention are disclosed.
- OCR and translation cancellation propagates through recognizers and providers. MyMemory chunk concurrency uses a coroutine-aware semaphore and cancellable retry delays.
- Removed 134 lines of unused live-scan/frame-signature code and an unused in-memory translation-result cache from `OverlayService`; active translation remains session-only in the visible overlay.
- Simplified the one-shot OCR coordinate offset after removing the unused scan-region cache path.
- Reading-order sorting is extracted into a pure Kotlin policy and covered by five tests for Japanese right-to-left rows, Korean/webtoon left-to-right order, overlapping row bands, stable empty/single-item behavior, and row direction.
- The reading-order test compilation regression was fixed by explicitly typing the empty input as `List<ReadingOrderItem<String>>`.
- The app header now uses the actual monochrome IRISORA launcher artwork rather than a placeholder star. This UI change passed run #222 / ID `50650738615`.
- The home screen now explains zero-retention behavior: no automatic saving or history, offline processing on-device, and online transmission of OCR text only after per-session approval.
- Performance settings now expose only the two implemented behaviors: Fast and Full coverage. Legacy `balanced` and `quality` preferences normalize to Full coverage; Fast prioritizes Japanese/Korean after initial detection and falls back when needed. Both the home screen and Settings use the same options.
- The custom translation overlay now exposes a screen-reader description that joins translated bubbles in reading order, ignores blank items, and announces content changes through a polite accessibility live region. Three pure Kotlin tests cover summary generation; per-bubble virtual accessibility nodes and physical-device TalkBack behavior remain unverified.
- Fast OCR mode now prioritizes the previous Japanese or Korean script together with Latin OCR after the initial scan. If the distinctive script is absent or the other script appears, the remaining recognizers run as a fallback. Chinese keeps full recognizer coverage because Han characters overlap with Japanese. Nine policy tests cover selection, script changes, mixed Japanese/Korean text, and fallback behavior.
- Japanese OCR script detection now prioritizes kana even when kanji is more frequent, preventing Japanese manga from being misclassified as Chinese solely by character counts. Hangul identifies Korean; Han-only text remains ambiguous. Five regression tests cover these rules (PR #3 merged; run #255 and PR check #263 passed).
- Offline model inventory now preserves coroutine cancellation while continuing to treat ordinary model-query errors as unavailable. Three regression tests cover success, ordinary failure, and cancellation propagation (PR #4 merged; runs #262 and #265 passed).
- The latest code validations are #255 (OCR script detection) and #262 (offline model cancellation); see evidence above.

## Static zero-retention guard

- `scripts/verify_zero_retention.py` is included in fast validation and passed run #230 / ID `50652900251` on commit `9d6655dea36a87dbf0d2a600d17c2c3c3aa6b29f`.
- The guard scanned 17 production Kotlin files and 20 reviewed DataStore settings keys on runs #255 and #262. The merged combined branch still needs a fresh source-guard run. It found no prohibited page-content persistence, media-library, database, app cache/file, analytics, or logging APIs. It also verified Android Keystore AES-GCM key storage, `allowBackup=false`, and `usesCleartextTraffic=false`.
- This is a static source regression check; it does not replace physical-device, process-death, SDK-internal-storage, or provider-retention verification.

## Audit findings — outstanding

- Unused live-scan and frame-signature code, including the unused in-memory `lastOverlayItems` translation cache, has been removed. Live scanning and unchanged-frame skipping are not implemented; do not claim those features exist.
- Balanced and Quality currently retain full recognizer coverage; their recognition behavior is not yet materially differentiated. Fast mode only reduces recognizer work for repeated Japanese/Korean scans after a script has been detected.
- Rotation, density changes, foldables, overlay geometry/clipping, accessibility, and physical-device behavior remain unverified.
- Static audit of 16 key Android source/config files found no page-content writes through file-output APIs, MediaStore, Room/SQLite, app cache/file directories, or logging APIs. DataStore stores preferences, translation settings, scan-area coordinates, and the encrypted Gemini API-key setting; the manifest disables Android backup and cleartext traffic. This is source inspection only, not a complete zero-retention proof.
- A full zero-retention audit across SDK-internal storage, process-death recovery, crash reporting, runtime file-system behavior, and provider-side retention remains pending.
- No physical Android device runtime test has been recorded in this session.
- The `[build-apk]` milestone trigger is verified by run #228. A new combined-code milestone APK build is being triggered after PRs #2–#5 merged. Normal pushes run unit tests and the static zero-retention guard; APK production is reserved for manual dispatch, version tags, or explicitly marked milestone commits.

## Product and privacy decisions

- Translation retention: **zero-retention by default**. One-click translations exist only for the active session; source captures, OCR text, translated text/images, and intermediate artifacts must be purged on completion, cancellation, failure, exit, and startup recovery. No automatic history, library entry, gallery save, backup, or cloud upload.
- Cloud: not required for the default flow. Any online translation must be an explicit per-session opt-in with a clear upload disclosure. Provider-side retention remains subject to provider terms.
- Model storage exception: installed OCR/translation model packs are app resources, not user comic content; their storage footprint must be disclosed and they must be removable. A strict no-residual-storage mode cannot guarantee offline translation unless required models are already available locally.
- Name: IRISORA. Tagline: Stories Beyond Language. Logo direction: simple modern black-and-white.
- Supported content: webtoons, manhwa, manga, manhua, and other illustrated comics.
- Planned capabilities: image translation studio, session-only glossary and OCR correction, ephemeral batch translation, and a reader that does not persist imported comic content or reading history.

## Governance

- `GODHOOD.md` contains the project constitution and reusable batch-first Godhood/ARISE workflow.
- `ARISE.md` defines the same batch-first execution loop for this repository.
- Batch-first development, milestone APK builds, evidence-based verification, and automatic continuation are the default across all current and future projects.
