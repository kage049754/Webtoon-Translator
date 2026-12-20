# IRISORA Implementation Status

Last updated: 2026-12-21

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active development branch: `improve/irisora-overlay-polish`; focused changes are validated on PR branches before merge.
- Latest implementation commit: `fff5d5dae573f1238a6d1655264885b66cd1da4a` (PRs #2–#16 merged; capture teardown, full-display/app-window resize, duplicate-session and scan-state guards, bounded OCR concurrency, notification branding, CI deduplication, and area-selection capture optimization).
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Implemented user-facing capability: floating MediaProjection overlay, scan-area selection, offline translation, optional MyMemory/Gemini online providers, secure Gemini key storage, overlay typography and background settings.
- The image translation studio, reader, and batch workflows are roadmap items, not implemented features.

## Latest verified CI

### Previous combined-code milestone APK (before PRs #7–#9)

- Workflow: Validate and Build Milestone APK
- Run: #279 / ID `50693251738`
- Commit: `d38728a5156982be6eb01a1a5bda1a10aa5a1b8b` on `improve/irisora-overlay-polish` (PRs #2–#6 merged).
- Result: **success** — unit tests, zero-retention source guard, debug APK assembly, APK verification, and artifact upload all completed.
- APK SHA-256: `f4605f49497ec072a71b02b3beaf7200ab8a7797f4405dfa1a1c8d2b23887508`; size 123,325,520 bytes.
- Artifact: `irisora-debug-apk`, ID `17393048109`; ZIP SHA-256 `36ced0cfd86bbe2ec3ae624fe9cb9b303293cd68a0200b86e6608b52d77b166a`.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50693251738/artifacts/17393048109
- This APK predates PRs #7–#16 and is not a valid artifact for the current merged implementation.

### Latest merged-code validation

- Run: #297 / ID `50694851003`
- Commit: `25c1f0f8baf38536be79390eb24e2f39c0dac957` on `improve/irisora-overlay-polish`.
- Result: **success** — unit tests and zero-retention source guard passed.
- Build output: `BUILD SUCCESSFUL in 1m 27s`.
- Guard: 21 production Kotlin files and 20 reviewed settings keys scanned; no prohibited page-content persistence or logging APIs detected.
- PR #8: Latin-script Spanish/French text now uses ML Kit Language ID instead of being prematurely classified as English; six tests passed.
- PR #9: foreground notification now uses the monochrome IRISORA open-book mark.
- This run validated source changes only; its milestone APK job was skipped. A new combined-code APK milestone is being triggered after PRs #10–#16.

### PRs #10–#16 — lifecycle, capture, OCR, and CI hardening

- PR #10 merged: https://github.com/kage049754/Webtoon-Translator/pull/10. Duplicate service start commands are rejected while a projection or capture manager is active, preserving the current session and its explicit online-translation consent. Four policy tests passed in run #300 / ID `50694959241`; zero-retention guard passed.
- PR #11 merged: https://github.com/kage049754/Webtoon-Translator/pull/11. Area selection now has a dedicated SELECTING_AREA state; taps and late selector callbacks cannot launch overlapping scans or reset an active scan. Selector cleanup runs on cancellation and failure. Runs #311 / ID `50695276931` and #312 / ID `50695281266` passed.
- PR #13 merged: https://github.com/kage049754/Webtoon-Translator/pull/13. CI concurrency groups use the source branch name so push and pull-request events for the same branch supersede duplicate work. Run #315 / ID `50695349125` passed.
- PR #14 merged: https://github.com/kage049754/Webtoon-Translator/pull/14. Android 14+ MediaProjection.Callback.onCapturedContentResize() resizes the virtual display and ImageReader for app-window sharing; the host activity is explicitly resizable. Two geometry tests passed in run #321 / ID `50695596072`; physical app-window behavior remains unverified.
- PR #15 merged: https://github.com/kage049754/Webtoon-Translator/pull/15. ML Kit recognizer requests are limited to two concurrent operations. Two tests verify the configured concurrency bound and permit release after cancellation. Run #326 / ID `50695791737` passed; the zero-retention guard scanned 23 production Kotlin files and 20 reviewed settings keys.
- PR #16 merged: https://github.com/kage049754/Webtoon-Translator/pull/16. Select Area mode opens the selector before taking a screenshot, avoiding a full-screen bitmap that was immediately discarded. Bitmap ownership was simplified. Run #330 / ID `50695951138` passed; the zero-retention guard scanned 22 production Kotlin files and 20 reviewed settings keys.
- These PR checks are fast-validation results, not APK verification. The combined-code milestone APK is being rebuilt after this documentation update.
- No physical-device or TalkBack runtime test is claimed.
### Merged manager shutdown hardening

- PR #6 merged: https://github.com/kage049754/Webtoon-Translator/pull/6
- Run: #275 / ID `50692675300`, commit `61acd4a06c9acbfbf81ed0092da5fce321ffcf25`.
- Result: **success** — unit tests and zero-retention source guard passed.
- Build output: `BUILD SUCCESSFUL in 1m 16s`.
- Guard: 19 production Kotlin files and 20 reviewed settings keys scanned.
- Changes: cancel scan jobs before SDK cleanup; close each recognizer/translator independently; add three close-failure regression tests.

### Supporting merged-code validations

- Run #273 / ID `50692578481`: **success**, previous APK milestone before PR #6.
- Run #269 / ID `50692091001`: **success**, `BUILD SUCCESSFUL in 1m 33s`; 18 production Kotlin files and 20 settings keys scanned.
- Run #270 / ID `50692248991`: **success**, architecture and ARISE documentation; `BUILD SUCCESSFUL in 1m 20s`.
- Run #262 / ID `50691611787`: **success**, offline model cancellation tests; PR #4 merged.
- Run #255 / ID `50691455246`: **success**, Japanese OCR script detection tests; PR #3 merged.
- Run #248 / ID `50691056057`: **success**, capture teardown hardening; PR #2 merged.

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
- PR #6 (merged) moves service-scope cancellation ahead of SDK cleanup and makes recognizer/translator close operations independent; three tests passed on run #275.
- PR #7 (merged) updates the capture pipeline on default-display rotation/density changes and swaps the ImageReader surface safely; five geometry policy tests passed on run #287.
- PR #8 (merged) routes Latin-script text through ML Kit language identification so Spanish/French are not automatically treated as English; six tests passed on run #297.
- PR #9 (merged) replaces the generic foreground-service notification glyph with a white monochrome IRISORA open-book mark.
- The previously verified APK artifact is run #279 and predates PRs #7–#16. It must not be treated as the current release candidate; the combined-code milestone build is being triggered now.

## Static zero-retention guard

- `scripts/verify_zero_retention.py` is included in fast validation and passed run #230 / ID `50652900251` on commit `9d6655dea36a87dbf0d2a600d17c2c3c3aa6b29f`.
- The latest merged combined-code guard passed run #273: 18 production Kotlin files and 20 reviewed DataStore settings keys scanned. PR #6's branch guard also passed run #275: 19 production Kotlin files and 20 reviewed settings keys. It found no prohibited page-content persistence, media-library, database, app cache/file, analytics, or logging APIs. It also verified Android Keystore AES-GCM key storage, `allowBackup=false`, and `usesCleartextTraffic=false`.
- This is a static source regression check; it does not replace physical-device, process-death, SDK-internal-storage, or provider-retention verification.

## Audit findings — outstanding

- Unused live-scan and frame-signature code, including the unused in-memory `lastOverlayItems` translation cache, has been removed. Live scanning and unchanged-frame skipping are not implemented; do not claim those features exist.
- Balanced and Quality currently retain full recognizer coverage; their recognition behavior is not yet materially differentiated. Fast mode only reduces recognizer work for repeated Japanese/Korean scans after a script has been detected.
- Default-display rotation/density and Android 14 captured-app-window resizing are implemented; physical-device behavior, foldables, overlay clipping, and full accessibility remain unverified.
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
