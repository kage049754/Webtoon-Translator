# IRISORA Implementation Status

Last updated: 2026-12-23

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active development branch: `improve/irisora-overlay-polish`; focused changes are validated on PR branches before merge.
- Latest merged implementation commits: `81cac12d41504d80b371a382664fb995f5e4776f` (PR #27 resource lifecycle), `9edcd24fa3601e46f1379fdce2db800b8e37d579` (PR #28 image studio), `8313052262062c72c88c0780e4d067b1a27f51fe` (PR #29 crop), `f2de3faf1d525c012e0419dfb3010bdf62a93a28` (PR #30 OCR correction), and `973298d16d84d079234ccbb1cd26d15bdd900a1a` (PR #31 bounded parallel translation).
- Latest governance documentation commits on this branch: `3f319716ab649a6632d913ecfaed686971379fc7` (ARISE), `7ed05561a8914f4c81618fc25396b964afc45195` (GODHOOD), and `ee0e53eb758e44da6165e7b89ea9a2a8c17755ad` (ROADMAP).
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Implemented user-facing capability: floating MediaProjection overlay, scan-area selection, offline translation, optional MyMemory/Gemini online providers, secure Gemini key storage, overlay typography/background settings, and a single-image in-memory translation studio with OCR-positioned preview overlays.
- The single-page Image Translation Studio is implemented through PRs #28–#31: Photo Picker import, bounded image decode, OCR-positioned overlay preview, zoom/pan, crop, editable OCR text, per-bubble re-translation, and bounded parallel translation. The built-in reader and ephemeral multi-page batch workflows remain roadmap items.

## Latest verified CI

### Latest milestone APK

- Workflow: Validate and Build Milestone APK
- Run: #333 / ID `50696286366`, attempt 2.
- Commit: `35f41ad866f4cff24a14d3d294974287eab92386` on `improve/irisora-overlay-polish` (PRs #2–#16 merged; PR #17 adds test-only CI/instrumentation support).
- Result: **success** — unit tests, zero-retention source guard, debug APK assembly, checksum verification, and artifact upload all completed.
- First attempt failed because Maven Central returned HTTP 429 during dependency resolution; rerunning the same commit succeeded without source changes.
- Unit-test output: `BUILD SUCCESSFUL in 1m 10s`.
- Guard: 23 production Kotlin files and 20 reviewed settings keys scanned; no prohibited page-content persistence or logging APIs detected.
- APK: `app-debug.apk`, 123,342,770 bytes (about 118 MiB).
- APK SHA-256: `fc1cfea41a343f7aa45cb8e44aae665cd602e203c1b74da699710e56d155efb8`.
- Artifact: `irisora-debug-apk`, ID `17395050480`, ZIP size 61,898,905 bytes.
- Artifact ZIP SHA-256: `f461a145b720552d29adbbe3ddfd542d0afd5fa8623f930e3dfd0fcd8ec98f36`.
- Verification: downloaded and extracted the artifact, confirmed APK archive integrity, and independently matched the APK SHA-256 to CI.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50696286366/artifacts/17395050480
- Artifact expires: 2027-01-03.
- This APK contains the merged app code through PR #16. PR #17 changes test/CI configuration, not app runtime code; a fresh milestone build is required to validate the updated pipeline.
- Physical-device installation and runtime behavior remain unverified.

### Multilingual OCR instrumentation coverage (PR #17, merged)

- PR: https://github.com/kage049754/Webtoon-Translator/pull/17
- Merge commit: `9d73c7079e13f3aede4306e0682df76300c7f810`.
- Run: #338 / ID `50696641820`, PR head `5108a072a41ccca27544c8bad8a50e09b690263d`.
- Result: **success** — `testDebugUnitTest`, `assembleDebugAndroidTest`, and the zero-retention source guard passed.
- The instrumentation APK compiled successfully. Four in-memory fixtures cover accented Spanish/Latin, Korean/Hangul, Japanese/Kana, and Chinese/Han.
- Guard scanned 23 production Kotlin files and 20 reviewed settings keys.
- The instrumentation tests were compiled, not executed on an emulator or physical device. Do not claim OCR accuracy until `connectedDebugAndroidTest` has actual device results.
- `TESTING.md` documents the commands and verification boundary.

### Supporting merged-code validations

- PRs #10–#16 are merged; details and focused validation runs are recorded below.
- Run #310 / ID `50695236663`: **success**, active branch after PR #10.
- Run #312 / ID `50695281266`: **success**, area-selection guard changes for PR #11.
- Run #315 / ID `50695349125`: **success**, CI concurrency deduplication for PR #13.
- Run #321 / ID `50695596072`: **success**, Android 14 captured-content resize for PR #14.
- Run #326 / ID `50695791737`: **success**, bounded OCR concurrency for PR #15.
- Run #330 / ID `50695951138`: **success**, skip unnecessary pre-selection capture for PR #16.

### Source-language override and text replacement overlays (PR #48 merged)

- PR: https://github.com/kage049754/Webtoon-Translator/pull/48
- Merge commit on `improve/irisora-overlay-polish`: `7f70e15b5233fb88d0f0e48932fb70b1151970dc`.
- PR-head workflow run #50899384823: **success** — JVM unit tests and Android 14 emulator OCR/UI tests passed; the milestone APK job was skipped.
- Settings now provide an explicit source-language override that takes precedence over incorrect English predictions and conflicting script guesses in floating offline/online scans and Image Translation Studio. Only the language code is stored.
- Image Translation Studio uses opaque sampled bubble-background patches by default to cover original lettering, and the floating overlay/studio share a luminance-based foreground contrast policy.
- Physical-device testing on textured artwork, long dialogue, and low-end devices remains outstanding. No new APK was produced by this PR validation run.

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


### Accessibility radio-option improvement (PR #20, merged)

- PR: https://github.com/kage049754/Webtoon-Translator/pull/20
- Merge commit: `15fe5503b2572a6c3037241ac1011100fead8f73`.
- Source change: the Fast / Full coverage options now form one Compose selectable radio group. Selection semantics live on the full option surface, while the nested Material RadioButton is non-clickable to avoid duplicate accessibility actions.
- Validation run: #364 / ID `50698829211`, commit `04d0f0e3409631b8ec3894a8b7c40634e0c4d0fe`.
- Run #364 / ID `50698829211` is on the PR's parent commit (`04d0f0e3409631b8ec3894a8b7c40634e0c4d0fe`), not the PR #20 head. It passed `testDebugUnitTest`, Android instrumentation test compilation, and the zero-retention source guard, but does **not** validate the radio-option change.
- The PR-head push workflow was cancelled when the PR merged; no successful test result for the new selectable semantics has yet been confirmed. This milestone build is intended to validate the merged source.
- Physical TalkBack behavior remains unverified.

### Current governance and validation boundary

- The ARISE/GODHOOD/ROADMAP documentation updates and the Settings accessibility-label change are committed on the active development branch; governance changes do not alter Android runtime behavior.
- PR #20 is merged. No new APK artifact was produced by run #364.
- Run #364 validates the parent source only; the PR #20 accessibility change still requires a fresh source/build validation. Physical-device OCR, overlay lifecycle, rotation/foldable, and TalkBack behavior remain unverified.

### Image Translation Studio (PRs #28–#31, merged)

#### PR #28 — in-memory studio foundation
- PR: https://github.com/kage049754/Webtoon-Translator/pull/28
- Merge commit: `9edcd24fa3601e46f1379fdce2db800b8e37d579`.
- Run #483 / ID `50704296474`: **passed** unit tests, Android instrumentation test compilation, and `scripts/verify_zero_retention.py`. The milestone APK job was skipped.
- Photo Picker import validates image MIME type, applies EXIF orientation, decodes directly from the selected content URI, and bounds preview allocation to a 4,096-pixel edge and 16-million-pixel maximum.
- Preview preserves image aspect ratio and renders translated text over OCR regions using source-image bounding boxes. Pinch zoom/pan and accessible Zoom in / Zoom out / Reset actions share a tested transform policy (scale bounded to 1×–4× with clamped pan).

#### PR #27 — resource lifetime foundation
- Merge commit: `81cac12d41504d80b371a382664fb995f5e4776f`.
- Run #470 / ID `50703546927`: **passed** unit tests, Android instrumentation test compilation, and zero-retention guard.
- In-flight resource leases defer ImageReader, OCR recognizer, translator, and language-identifier closure until active work releases resources. ML Kit task awaiting drains native tasks after coroutine cancellation before caller-owned bitmaps/clients are released.

#### PR #29 — in-memory crop
- PR: https://github.com/kage049754/Webtoon-Translator/pull/29
- Merge commit: `8313052262062c72c88c0780e4d067b1a27f51fe`.
- Run #506 / ID `50705966533` on the final PR head: **passed** unit tests, instrumentation test compilation, and zero-retention guard.
- Crop selection maps drag coordinates into source pixels, clamps to image bounds, rejects undersized/non-finite selections, creates a new in-memory bitmap, transfers session ownership, and retires the previous bitmap safely. Crop-specific boundary tests cover reverse-direction drags, clamping, non-finite coordinates, and minimum crop size.

#### PR #30 — editable OCR and per-bubble correction
- PR: https://github.com/kage049754/Webtoon-Translator/pull/30
- Merge commit: `f2de3faf1d525c012e0419dfb3010bdf62a93a28`.
- Run #499 / ID `50705167330`: **passed** unit tests, instrumentation test compilation, and zero-retention guard.
- Recognized bubble text is editable. Editing invalidates the stale translation; re-translation uses the installed offline model and retains the original OCR bounds for overlay alignment.

#### PR #31 — bounded concurrent bubble translation
- PR: https://github.com/kage049754/Webtoon-Translator/pull/31
- Merge commit: `973298d16d84d079234ccbb1cd26d15bdd900a1a`.
- Run #502 / ID `50705592766`: **passed** unit tests, instrumentation test compilation, and zero-retention guard.
- Independent bubbles are translated concurrently through the existing two-request ML Kit semaphore. `awaitAll()` preserves original OCR order for result cards and overlay placement.

#### Retention and verification boundary
- Images, OCR text, manual edits, crop results, and translations stay in the active studio session only. No image export, gallery save, history, persistent page cache, or page-content upload path was added.
- PR runs compiled Android instrumentation tests but did not execute them on an emulator or physical device. Photo Picker behavior, crop ergonomics, preview rendering, OCR accuracy, low-memory behavior, actual translation speed, and TalkBack remain to be tested on-device.
- None of PR #27–#31 produced a milestone APK. The previous verified APK in this document (run #333) predates the studio and lifecycle changes; a fresh merged-source milestone build is required.
- A new milestone APK build is triggered from the post-PR #31 development head by this status update. It must pass unit tests, instrumentation-test compilation, zero-retention validation, APK assembly, checksum recording, and artifact upload before the APK is described as available.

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
- The current GitHub connector query found no workflow run associated with the three documentation-only governance commits. This is not a CI pass; source/build validation remains outstanding for the next implementation batch.

## Product and privacy decisions

- Translation retention: **zero-retention by default**. One-click translations exist only for the active session; source captures, OCR text, translated text/images, and intermediate artifacts must be purged on completion, cancellation, failure, exit, and startup recovery. No automatic history, library entry, gallery save, backup, or cloud upload.
- Cloud: not required for the default flow. Any online translation must be an explicit per-session opt-in with a clear upload disclosure. Provider-side retention remains subject to provider terms.
- Model storage exception: installed OCR/translation model packs are app resources, not user comic content; their storage footprint must be disclosed and they must be removable. A strict no-residual-storage mode cannot guarantee offline translation unless required models are already available locally.
- Name: IRISORA. Tagline: Stories Beyond Language. Logo direction: simple modern black-and-white.
- Supported content: webtoons, manhwa, manga, manhua, and other illustrated comics.
- Planned capabilities: image translation studio, session-only glossary and OCR correction, ephemeral batch translation, and a reader that does not persist comic content or reading history.

## Governance

- `GODHOOD.md` contains the project constitution and reusable batch-first workflow plus the mandatory continuous self-improvement mandate.
- `ARISE.md` defines the same execution loop and requires independent research, product/code audits, roadmap expansion, implementation, and evidence-based reassessment on every ARISE cycle.
- `ROADMAP.md` now includes Phase 6, a recurring continuous product and engineering improvement workstream.
- These governance documentation commits do not change Android runtime code. No workflow run was returned for the documentation-only commit; no new APK or source-test result is claimed.


## ARISE update — 2026-12-21

### PR #32 — session-only preferred terminology (merged)
- PR: https://github.com/kage049754/Webtoon-Translator/pull/32
- Merge commit: `70e41462d47cbd4f92753cec1b0302b3c76a6980`.
- PR-head run #518 / ID `50707318969`: **passed** unit tests, Android instrumentation-test compilation, and the zero-retention source guard. The APK job was skipped by workflow design.
- Added temporary preferred wording to Image Translation Studio. Matching is literal and case-insensitive; longer phrases take precedence; replacements run in one pass; raw model translations are retained only in Compose session state so edits recompute without cascading replacements.
- Added six policy tests for case-insensitive matching, phrase precedence, non-cascading replacement, blank entries, unmatched terms, and null translations.
- Terms and edits are discarded when the studio closes; no DataStore, file, history, or network persistence was introduced.

### Android 14 emulator OCR execution — current validation batch
- The earlier PR #19 workflow change passed Android 14 emulator instrumentation on run #468 / ID `50703334960`, including the real ML Kit OCR fixtures and report upload. PR #19 is stale and diverged from the active branch, so its commits were not merged.
- A current-base implementation is in branch `ci/irisora-emulator-ocr-current`: it adds the emulator job to the active workflow, runs `connectedDebugAndroidTest`, uploads reports, makes milestone APK assembly depend on both fast validation and emulator instrumentation, and improves the Chinese Han-only fixture by invoking the Chinese recognizer directly.
- The current branch also updates README and TESTING documentation to reflect the implemented image studio and emulator/device verification boundary.
- Final merged-source run #529 / ID `50760994465`: **success** — fast unit tests, zero-retention source guard, Android 14 emulator OCR instrumentation, debug APK assembly, APK non-empty check, SHA-256 recording, and artifact upload all passed.
- The base-branch push validation run #519 / ID `50759597856` was also still running at the time of this update.
- Physical-device OCR accuracy, vendor-specific behavior, TalkBack, overlay rotation/clipping, foldable behavior, and zero-retention process-death behavior remain unverified.


### Final merged-source milestone — run #529
- Run: #529 / ID `50760994465`.
- Commit: `d7dbc6d17f801eb1074fbfb5ecb8feafab4b9f94` on `improve/irisora-overlay-polish`.
- Result: **success** for all jobs: fast validation, Android 14 emulator instrumentation, and milestone APK.
- Emulator: Android 14 (API 34), Google APIs x86_64. Four ML Kit OCR fixtures executed: Spanish/Latin, Korean/Hangul, Japanese/Kana, and Chinese/Han. Actual XML report: 4 tests, 0 failures, 0 errors, 0 skipped; execution time 1.731 seconds.
- Test report artifact: `irisora-android-test-results`, ID `17421580202`, ZIP size 22,369 bytes; expires 2027-01-04.
- APK: `app-debug.apk`, 123,457,802 bytes (about 118 MiB).
- APK SHA-256: `2bbc2c7d6dc090baeabf404c88714466d2800962a5e148016dca0377ce54c806`.
- Artifact: `irisora-debug-apk`, ID `17419854110`, ZIP size 62,012,526 bytes.
- Artifact ZIP SHA-256: `5a4e898b6a61213c5cb067362127c3be7b3825759037a5f8f001033df6f14718`.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/50760994465/artifacts/17419854110
- Artifact expires: 2027-01-04.
- Independent verification: downloaded the ZIP, `unzip -t` passed, extracted APK size matched 123,457,802 bytes, APK SHA-256 matched the CI log exactly, and the APK archive passed `unzip -t`.
- Runtime boundary: Android 14 emulator OCR fixtures are verified. Physical-device install/use, overlay lifecycle, TalkBack, OEM behavior, rotation/foldables, and process-death zero-retention remain unverified.


### PR #34 — Unicode-safe overlay text wrapping (merged)
- PR: https://github.com/kage049754/Webtoon-Translator/pull/34
- Merge commit: `e0b7ef0aa05fa5b227d010e8186ee4b386f5b93d`.
- PR-head run #536 / ID `50762723197`: **passed** unit tests, zero-retention guard, and Android 14 emulator OCR instrumentation.
- Merged-source run #537 / ID `50763928558`: **passed** fast validation and Android 14 emulator instrumentation.
- Added seven JVM regression tests covering CJK script detection, supplementary Han ideographs, emoji/surrogate pairs, code-point tokenization, Latin word tokenization, whitespace, and empty input.
- Replaced UTF-16 Char iteration with Unicode code-point iteration in the overlay text wrapper. The renderer now detects Han, Hiragana, Katakana, and Hangul using Unicode script metadata and preserves supplementary code points when splitting long words.
- Corrected the font-fit fallback so its fallback line wrapping and draw font size use the same size.
- Run #537 Android 14 report: 4 OCR tests, 0 failures, 0 errors, 0 skipped; execution time 2.423 seconds.
- Run #537 artifact: `irisora-android-test-results`, ID `17422363096`, ZIP size 22,345 bytes; expires 2027-01-04.
- Overlay visual layout still requires physical-device and screenshot-based verification across narrow bubbles, vertical writing, dynamic font scaling, and OEM font fallback.
- A fresh milestone APK is requested for the merged Unicode-safe overlay implementation; it must pass the full fast-validation, emulator, APK checksum, and artifact checks before it is considered current.


## ARISE continuation — grapheme-cluster-safe overlay wrapping

- Branch: `fix/irisora-grapheme-safe-overlay`, based on merged milestone `de2368944be327b0b4a844cd1bba79e4a0443157`.
- Improvement: replace code-point-only wrapping boundaries with Android ICU character BreakIterator boundaries. This prevents splitting combining sequences, emoji skin-tone modifiers, variation selectors, regional-indicator flags, and zero-width-joiner emoji families.
- The app's `minSdk` is 24; Android ICU `BreakIterator.getCharacterInstance(Locale)` is available from API 24. See the [Android ICU BreakIterator API](https://developer.android.com/reference/android/icu/text/BreakIterator).
- Added Android instrumentation cases for combining marks, ZWJ emoji, flags, variation selectors, skin-tone modifiers, mixed CJK/emoji text, and supplementary Han characters. The synthetic fixtures remain in memory.
- JVM tests cover script detection and Latin word tokenization without invoking Android framework APIs.
- Validation is pending. Do not mark this improvement complete until fast tests, zero-retention guard, Android 14 instrumentation, and the PR-head workflow have passed.


## ARISE continuation — Image Translation Studio live status accessibility

- Branch: `a11y/irisora-studio-live-status`, based on merged grapheme-safe milestone `c48fe21f6be911e2cb4f43e659dc1c88de29a48f`.
- The studio's changing progress, success, and error message is now rendered with Compose `LiveRegionMode.Polite` semantics so assistive technology can announce updates without interrupting ongoing speech.
- Added an Android Compose UI semantics test that verifies the live-region property on the production status-message composable.
- Added Compose UI test dependencies only to the test/debug configurations; no production runtime dependency was added.
- Validation is pending. TalkBack behavior across OEM versions still requires physical-device testing.


## ARISE continuation — verified grapheme wrapping and studio live status

### PR #36 — grapheme-cluster-safe overlay wrapping (merged)
- PR: https://github.com/kage049754/Webtoon-Translator/pull/36
- Merge commit: `c48fe21f6be911e2cb4f43e659dc1c88de29a48f`.
- PR-head run #555 / ID `50816235143`: **success** — unit tests, zero-retention guard, Android 14 emulator.
- Merged-source run #557 / ID `50817529797`: **success** — unit tests, zero-retention guard, Android 14 emulator, APK assembly, SHA-256 check, and artifact upload.
- Android 14 XML report: 11 tests, 0 failures, 0 errors, 0 skipped (4 OCR + 7 grapheme-boundary tests).
- Verified APK artifact: `irisora-debug-apk`, ID `17446035871`, 62,014,130-byte ZIP; extracted APK 123,457,802 bytes (118 MiB).
- APK SHA-256: `16a5202cf82e626dc6da19928e6ba008f23b8fd29bf39ba0af5150b2a8bcea38`.
- Independent verification: artifact ZIP passed `unzip -t`; extracted APK passed `unzip -t`; APK SHA-256 matched the CI log exactly.
- Artifact expires 2027-01-04. Physical-device visual wrapping, vertical writing, dynamic font scaling, and OEM font fallback remain unverified.

### PR #37 — polite live status for Image Translation Studio
- PR: https://github.com/kage049754/Webtoon-Translator/pull/37
- Head commit: `83a90f95eb030ac448d5efcf3389ac9f9ae3c7dd`.
- Run #572 / ID `50820102122`: **success** — unit tests, zero-retention guard, Android 14 emulator instrumentation.
- Android 14 XML report artifact: `irisora-android-test-results`, ID `17445959930`, 41,458 bytes; digest `sha256:2f92c824d930b3faa63bfab78a5c23935fc77fb3254b7219456c18235eaeddcf`.
- Independently inspected XML: 12 tests, 0 failures, 0 errors, 0 skipped. The new `StudioStatusAccessibilityTest.statusMessageIsExposedAsPoliteLiveRegion` passed alongside the four OCR and seven grapheme tests.
- The production status message is now exposed with Compose `LiveRegionMode.Polite`; UI behavior is unchanged apart from accessibility semantics.
- TalkBack speech timing and OEM behavior remain unverified on physical devices.


## ARISE continuation — online translation resource bounds (2026-12-21)

### Keyless online provider and local-first boundary
- The app already defaults to offline mode and uses downloadable ML Kit on-device translation models for the supported offline source languages.
- Online mode defaults to MyMemory and does not require a user API key. Gemini remains optional and requires a user-supplied key. This is a keyless public endpoint, not a guarantee of unlimited/free availability; rate limits, availability, and provider terms remain external.
- Per-session online consent remains mandatory. Only OCR text is sent through this text-translation path; screenshots are not sent by this provider path.

### Online request memory and CPU improvements — in progress
- Added `Utf8TextChunker`, which calculates UTF-8 lengths incrementally instead of repeatedly encoding growing strings. Long CJK text is split at Unicode code-point boundaries, avoiding broken UTF-16 surrogate pairs and reducing temporary allocations.
- Added `BoundedHttpResponseReader` with a 32 KiB response cap so an unexpectedly large provider response cannot consume unbounded memory.
- Added JVM tests for CJK byte limits, emoji surrogate pairs, whitespace boundaries, long unbroken text, UTF-8 response decoding, and response-size rejection.
- Validation is pending on the final PR head. Do not claim CPU/memory gains until tests pass and physical-device profiling measures them.
- Follow-up work remains: measure request count and latency on real OCR samples, review retry policy against provider rate limits, and benchmark low-end devices. No paid API or new key requirement is introduced.


## ARISE continuation — bounded ZIP/CBZ archive reader groundwork (2026-12-21)

- PR #38 draft branch's archive implementation was validated on its corrected code head `1bd7090f6abf39796911f96a3f377094df473194`. Run #602 / ID `50824591880`: **success** — JVM unit tests, zero-retention guard, and Android 14 emulator instrumentation. The milestone APK job was skipped for pull-request validation.
- Android test artifact `irisora-android-test-results`, ID `17448391927`, digest `sha256:61fa65eccbc1b94061be513199032906ca3d5bb1e00acf864b6a336460189a56`. Independently inspected XML: 11 tests, 0 failures, 0 errors, 0 skipped (4 multilingual OCR + 7 grapheme-boundary checks).
- Archive JVM tests passed in the fast validation job. They cover order, duplicate names, signature checks, limits before/after the selected page, and full compressed-size accounting including central-directory/trailing bytes.
- The code was copied to `feature/irisora-archive-import-core-v2`, based on the updated development branch after PR #39, to avoid overlapping documentation conflicts. Revalidation is required on this new PR head.
- The archive reader indexes metadata without extracting page entries; page content is accumulated only for the selected bounded entry and held in memory. It supports ZIP/CBZ with JPEG/PNG/WebP pages. No RAR/7z support is claimed.
- This remains backend groundwork, not a user-facing reader. Picker integration, multi-page navigation, session cleanup on cancel/exit/process death, actual image decoding, and on-device RAM profiling remain outstanding.


## ARISE continuation — online resource bounds and archive reader merged (2026-12-21)

### PR #39 — online text preparation and response memory bounds (merged)
- Merge commit: `29b355b08145874fd49f9fafe7dcf2c42baab427`.
- Replaced repeated UTF-8 encoding of growing strings with incremental byte counting and code-point-safe chunk splitting for the keyless MyMemory request path.
- Added a strict 32 KiB provider response-body limit.
- PR-head run #601 / ID `50824507588`: **success** — unit tests, zero-retention guard, and Android 14 emulator instrumentation.
- Android report artifact `irisora-android-test-results`, ID `17447408707`, digest `sha256:052efc06b0a44917801db74a38544826d86233f5ba53222d2064778fe0420735`; independently inspected XML: 12 tests, 0 failures, 0 errors, 0 skipped.
- This bounds allocations and response size; no physical-device CPU or memory gain is claimed yet. MyMemory remains an external keyless endpoint with provider-side rate limits, availability, and terms. Gemini remains optional and needs a user key. Per-session approval for online text submission remains required.

### PR #40 — bounded ZIP/CBZ archive reader groundwork (merged)
- Merge commit: `5e6840f3a843736b24bf4a1b96d9a6e857ac6fa9`.
- PR-head run #625 / ID `50826548137`: **success** — unit tests, zero-retention guard, and Android 14 emulator instrumentation; milestone APK intentionally skipped on PR validation.
- Android report artifact `irisora-android-test-results`, ID `17449237519`, digest `sha256:8c067d9e12e0db164308cbeb008a64633696ec074e71683a4b4cbe01964440e0`; independently inspected XML: 12 tests, 0 failures, 0 errors, 0 skipped.
- ZIP/CBZ indexing retains metadata only and never extracts entries. Selected JPEG/PNG/WebP page bytes are read by entry ordinal into one bounded in-memory array. Full archive byte accounting includes central-directory/trailing bytes, and expanded-size limits apply to entries both before and after the selected page.
- The reader is backend groundwork only. Picker UI, page navigation, decoded bitmap lifecycle, and ephemeral batch translation remain unimplemented.

## ARISE continuation — offline language coverage and low-memory OCR (2026-12-21)

### Offline language management — independently validated branch
- The selectable offline language catalog intersects ML Kit translation language codes with the currently supported OCR scripts; it does not expose translation languages that the app cannot currently recognize.
- Regional Language ID tags normalize into the model catalog; Filipino `fil` maps to ML Kit's `tl` code. The experimental Esperanto entry was removed from the evaluated allowlist.
- Installed model inventory now uses one `getDownloadedModels` call rather than serial per-language installed checks.
- Model installs are user-initiated and Wi-Fi-only. No automatic downloads or online fallback are started when an offline model is missing.
- Corrected branch run #626 / ID `50826731687`: **success** — unit tests and zero-retention guard; Android 14 emulator instrumentation passed. Report artifact `17449207418`, digest `sha256:872f8c7b918de11c6a536c464cd2a4171cd1a7e648fa9784e24610cffc2d16d5`; independently inspected XML: 12 tests, 0 failures, 0 errors, 0 skipped.
- This branch is being consolidated with the lazy OCR client lifecycle on the current merged base. The combined PR-head validation is pending.

### Lazy OCR client lifecycle — validation pending on consolidated branch
- `TextRecognitionManager` now creates recognizer clients only when selected, rather than allocating all four native clients when a scan manager is constructed.
- Fast mode retires unneeded Japanese/Korean clients after distinctive script detection; Full coverage remains selectable. A later changed/mixed-script page can recreate a client through fallback. Active operations retain leases until completion before native client close.
- New installs default to Fast; existing legacy `balanced`/`quality` settings still normalize to Full coverage.
- JVM policy tests cover recognizer retention and performance-mode normalization. No measured RAM, CPU, battery, or latency gain is claimed until combined PR validation and physical low-end device benchmarks pass.


### Combined offline-first and low-memory implementation — in progress
- Consolidated the validated offline-language catalog and lazy OCR client work on a branch based on the post-PR #40 development head.
- Both the floating overlay and Image Translation Studio now read the same saved Fast/Full OCR setting. The studio no longer forces Full mode regardless of the user's setting.
- The combined branch adds no new translation provider or required API key. MyMemory remains the no-key optional online path; Gemini remains optional and key-based. Online consent remains per session.
- Final combined PR-head validation is pending. Independent offline-language run #626 and archive PR #40 run #625 passed on their respective heads, but they do not replace validation of the consolidated source.
- No RAM, latency, CPU, or battery improvement is marked Verified until the combined tests pass and representative physical low-end Android measurements are recorded.


### Additional resource reduction — lazy language ID and Gemini payload bounds
- Added a reusable `LazyInFlightResource` helper with synchronized lazy creation, active-operation leases, and deferred close. JVM tests cover zero creation before first use, concurrent lease reuse, deferred close, and rejection after close.
- `TranslationManager` now creates the ML Kit Language Identifier only when script detection cannot resolve the source and statistical identification is needed. Distinctive Japanese/Korean text avoids allocating that extra client.
- `OnlineTranslationManager` is created with the foreground service but now leaves its Language Identifier unallocated until an approved online translation call actually needs it.
- Gemini request bodies are capped at 128 KiB and response reads at 128 KiB. MyMemory retains its 450-byte query safety margin and 32 KiB response cap.
- These changes are pending consolidated PR-head validation. The limits are hard safety bounds, not measured performance results. Physical-device native memory and request latency profiling remain outstanding.


## ARISE milestone — offline-first, low-resource and online request bounds (2026-12-21)

### PR #42 — merged and validated
- PR: https://github.com/kage049754/Webtoon-Translator/pull/42
- Merge commit: `bdd59fb39e99e2e3a5e5c2e0d73cc301063ee9f2`.
- PR-head commit: `37a1c9980cdf0fc763df7414a32db5cb254903e9`.
- Run #693 / ID `50830590998`: **success** — Gradle JVM unit tests, zero-retention source guard, and Android 14 emulator instrumentation.
- Fast validation: `BUILD SUCCESSFUL`; zero-retention guard scanned 42 production Kotlin files and 20 reviewed settings keys with no prohibited page-content persistence or logging APIs detected.
- Android instrumentation artifact `irisora-android-test-results`, ID `17449643727`, 54,663 bytes, digest `sha256:72420debee8d0871cfc03e805dfa59f293f084cc622887e9a33f601862879361`. Independently inspected XML: 12 tests, 0 failures, 0 errors, 0 skipped.
- Offline model catalog now intersects available ML Kit Translate languages with the regularly evaluated OCR-language set, normalizes regional Language ID tags and Filipino `fil`/`tl`, uses one model-inventory query, and requires explicit Wi-Fi-only model installation. Missing models never trigger silent online fallback.
- Fast mode is the new-install default; Full remains selectable and saved Full/legacy balanced/quality values remain Full. OCR recognizers are lazy-created and Fast mode retires unneeded Japanese/Korean clients after distinctive script detection, recreating them when fallback is needed.
- The floating overlay and Image Translation Studio now use the same saved Fast/Full setting.
- Language-ID clients are lazy and lease-protected, avoiding allocation for offline CJK text resolved by script detection and avoiding online language-ID allocation until an approved online translation call needs it. Active SDK operations complete before close.
- MyMemory remains the no-key optional online provider with a 450-byte UTF-8 query safety margin and 32 KiB response cap. Gemini remains optional/key-based and its serialized request/response bodies are capped at 128 KiB. Online consent remains per session.
- These are structural resource and payload bounds, not measured RAM/CPU/battery/latency improvements. Physical low-end-device benchmarking and real network/provider quota testing remain outstanding.

### Current verified code milestones
- PR #39 online UTF-8 chunking and response bounds merged as `29b355b08145874fd49f9fafe7dcf2c42baab427`; run #601 succeeded and its 12-test Android 14 report was inspected.
- PR #40 bounded streaming ZIP/CBZ page-reader groundwork merged as `5e6840f3a843736b24bf4a1b96d9a6e857ac6fa9`; run #625 succeeded and its 12-test Android 14 report was inspected.
- PR #41's earlier partial lazy-OCR branch was closed after the code was consolidated, compile-fixed, tested, and merged in PR #42.
- PR #37 live-region accessibility remains merged as `2f654a9028dcb3c62f2167a4e0dcd2430a573a56`.

### APK boundary
- Current integrated debug APK was built from PR #55's validated integration commit `49b8ba6ff8c6ed3c8b1cd0e41eacbd4d3c1a1310` by push run #50903966335; artifact ID `17482981907`.
- APK size: 124,150,083 bytes (119 MiB). SHA-256: `e5b85ac1643adbf4d09fe55971b52fbf545edd691bd5582e4e7c0cd5e6500ba9`.
- The downloaded artifact was extracted locally; the APK is recognized as an Android package and passed ZIP integrity testing. The SHA-256 matches the CI verification log.
- The artifact is a universal debug APK containing arm64-v8a, armeabi-v7a, x86, and x86_64 native libraries. Artifact expiry: 2027-01-04.
- Emulator success does not imply physical-device installation, runtime, OCR accuracy, battery, OEM compatibility, or TalkBack verification.


## ARISE continuation — resolution-aware Fast OCR working images (2026-12-21)

- Added a pure Kotlin `OcrBitmapScalePolicy`: Fast mode creates a temporary OCR bitmap capped at 1,920 pixels on the longest edge; Full mode preserves the original source resolution.
- Applied the same policy to the floating screen-capture overlay and Image Translation Studio. The original full-resolution image remains available for preview and background-color sampling.
- OCR bounding rectangles are mapped back with outward floor/ceil rounding and clamped to source bounds before overlay offsets/preview rendering are applied.
- Temporary scaled bitmaps are recycled immediately after OCR completes. The original image remains session-owned and follows the existing cleanup path.
- Added JVM tests for portrait and landscape scaling, Fast/Full behavior, outward coordinate restoration, fractional boundaries, and edge clamping.
- This is pending PR-head validation. No OCR accuracy, RAM, CPU, battery, or latency gain is claimed until emulator checks pass and representative low-end physical-device benchmarks are recorded.

## OCR and language-identification focus update

- Added page-level language sampling (up to ML Kit's 200-character input limit) and page context for short Latin dialogue; script detection overrides false statistical language guesses for Japanese, Korean, and Chinese.
- Added explicit normalization for Filipino `fil` to the provider code `tl`.
- Used ML Kit line confidence to choose between overlapping recognizer outputs; bounding-box and confidence metadata are carried through scaling.
- Replaced the ambiguous offline `EN?` no-result indicator with distinct no-text/no-translation states and diagnostic messages.
- Improved replacement overlays with modest expansion bounded by neighboring OCR regions and clipping to the replacement patch.
- This branch is under validation. Device-level OCR recall, precision, and visual typography still require fixture and physical-device checks; no measured accuracy or performance improvement is claimed yet.

## Language identification confidence refinement

- Source-language selection now consumes ML Kit's candidate confidence distribution, requiring a 0.50 minimum top score and a 0.12 lead over the next candidate.
- Ambiguous confidence distributions are treated as unknown rather than silently accepted as English; short Latin lines still inherit the page-level sample.
- Han-only text no longer hardcodes Chinese because it can also be Japanese kanji. Kana/Hangul retain direct Japanese/Korean script classification.
- Added unit coverage for close English/French scores, clear source scores, low confidence, undetermined values, and Han-only ambiguity. This change is under separate validation.


## Long-page tiled OCR

- Long portrait/landscape comic strips preserve the short-edge lettering scale in Fast mode rather than shrinking the complete strip to one 1,920-pixel bitmap.
- OCR processes oversized pages sequentially as 2,560-pixel tiles with 256-pixel overlap, restores detections to original page coordinates, and merges duplicate detections across tile seams.
- Temporary tile bitmaps are recycled after each tile. The original page remains session-owned and follows the existing zero-retention cleanup path.
- JVM tests cover tile grids, overlap, and bounds; an Android 14 fixture checks OCR at the top and bottom of a generated 4,000-pixel page.
- Physical-device memory, speed, and accuracy measurements remain outstanding; emulator validation is not represented as a physical-device benchmark.


## PR #47 — language identification and minimal home (2026-12-22)

- Merge commit: `a89f4ae24312c562648e76af3185b54146b86e56`.
- Han-dominant OCR text is no longer accepted as English solely because ML Kit's statistical page/line identifier returns `en`. If no non-English page or line signal exists, detection remains unknown rather than silently showing English. This policy applies to offline and online source-language detection.
- Added regression coverage for Han-dominant source-language resolution, non-English page hints, and combined short Spanish dialogue. The Spanish page fixture uses the real ML Kit language-identification client.
- Simplified the launch screen to IRISORA branding, an Offline/Online switch, a Fast/Full selector, and Start Overlay, Scan Area, and Translate an Image actions.
- Moved capability, privacy, no-history, provider-handling, and permission explanations to Settings → About IRISORA / Privacy & data / Permissions.
- Selecting Online does not grant network consent. The explicit per-session approval dialog remains required when starting an online overlay.
- Run #767 / ID `50860464193`: fast validation and the zero-retention guard passed; the guard scanned 48 production Kotlin files and 20 reviewed settings keys. Android 14 instrumentation: 16 passed, 0 failures, 0 errors, 0 skipped. Test artifact: `17462483788`.
- The current merged-source APK is documented under the latest PR #55 milestone section; run #767 remains historical evidence for its own source revision only.


## ARISE milestone — multilingual OCR and overlay integration (2026-12-22)

### PR #55 — merged and verified
- PR: https://github.com/kage049754/Webtoon-Translator/pull/55
- Merge commit: `005dbc5ea91414ef855f6d8d13a991db43b4cb31`.
- Integrated Devanagari OCR using the bundled ML Kit recognizer and added Hindi to the offline source-language catalog.
- Preserved Unicode combining marks in both OCR text sanitization and translation-overlay quality checks. Short valid Hindi output such as `हैं`, `क्यों`, and `स्त्री` is no longer rejected as punctuation/noise.
- Devanagari pages retain full recognizer coverage in Fast mode; a Devanagari-only first pass cannot reliably discover CJK/Korean text it did not recognize. Japanese/Korean fast paths remain optimized.
- Added Android 14 fixtures for Hindi OCR and page-level language identification in Spanish, Filipino, French, and Indonesian, alongside Japanese/Korean/Chinese OCR coverage.

### CI and APK evidence
- Push run #50903966335: **success**. Fast JVM validation, retry-helper tests, zero-retention guard, Android 14 instrumentation (22 passed, 0 failures), milestone APK assembly, checksum verification, and artifact upload all passed.
- PR validation run #50903976162: **success**. Fast validation and 22 Android 14 instrumentation tests passed; APK build was correctly skipped for the pull-request event.
- Artifact: `irisora-debug-apk`, ID `17482981907`, archive size 62,709,949 bytes. GitHub run: https://github.com/kage049754/Webtoon-Translator/actions/runs/50903966335
- Extracted APK: `app-debug.apk`, 124,150,083 bytes (119 MiB). SHA-256: `e5b85ac1643adbf4d09fe55971b52fbf545edd691bd5582e4e7c0cd5e6500ba9`.
- Local verification: APK recognized as an Android package; ZIP integrity test passed; CI verified non-empty APK and recorded the same SHA-256. APK contains native libraries for arm64-v8a, armeabi-v7a, x86, and x86_64.
- The debug APK is ready for physical-device smoke testing. Emulator success does not establish real-device OCR accuracy, battery use, TalkBack behavior, or OEM compatibility.

### Related merged fixes
- PR #48: manual source-language override, opaque replacement patches, and shared overlay contrast policy.
- PR #52: five-attempt transient HTTP 429 dependency retry budget and regression tests.
- PR #54: Unicode-safe translation-overlay quality policy.
- PR #55: integrated Devanagari/Hindi OCR, Unicode-safe OCR filtering, language-ID fixtures, and non-cancelling CI concurrency groups.



## ARISE continuation checkpoint — 2026-12-22

### Completed in this execution
- PR #57 merged: 313622ec7bd6ead743f1bb682721aeea467f3451; balanced page-language samples across OCR regions with bounded per-region contribution and Unicode-safe truncation.
- PR #58 merged: 3e19414acf41b26cd3fc965d1ef4b28ebf2056b8; stores and unregisters the MediaProjection callback during teardown, while preserving the system-initiated onStop cleanup path.
- PR #58 push run 50979268649: fast validation passed; Android 14 multilingual OCR passed; APK job skipped because this was a PR validation workflow.
- PR #58 pull-request run 50979291102: fast validation passed; Android 14 multilingual OCR passed; APK job skipped as expected.
- Integrated source run 50979085024 for commit 313622ec7bd6ead743f1bb682721aeea467f3451: fast validation passed; Android 14 multilingual OCR passed; no APK produced by that run.
- Physical-device MediaProjection lifecycle smoke test remains unverified; checklist added to TESTING.md. Emulator results do not replace Android 14/15 physical-device validation.

### Current repository state
- Integration branch: improve/irisora-overlay-polish
- Current HEAD before this documentation checkpoint: 3e19414acf41b26cd3fc965d1ef4b28ebf2056b8
- Latest merged PR: #58.
- Milestone APK workflow triggered by the merge: run 50980634556, initially queued when inspected. Its final result and artifact have not yet been verified.

### Exact next execution
1. Inspect run 50980634556 until it completes; inspect job steps and logs if it fails.
2. If the APK job succeeds, inspect artifact name, ID, size, expiry, download and verify the extracted APK package, ZIP integrity, and SHA-256; record the exact evidence here. If it fails, diagnose logs, fix the root cause, and rebuild.
3. Continue the Phase 1 MediaProjection/foreground-service audit. PR #58 only hardens callback cleanup; it does not complete Android-version matrix or physical-device validation. Add tests for the next concrete lifecycle gap and preserve manual verification as outstanding.
4. Then proceed through the highest-priority unfinished roadmap task; do not ask the user to initiate the next task.

### Response-boundary rule
This checkpoint is an execution resume point, not a request for user input. Never say the next steps are as a handoff or ask whether to continue. Resume automatically when execution is available. Do not claim a background process is running after the current tool runtime ends.


## ARISE execution checkpoint — 2026-12-22

### Completed and verified
- PR #59 merged as `63a1d762d58b0ff86f5f623caa684c89723a9d65`; GODHOOD.md and ARISE.md require tracking every task, action, queue, wait, and long-running operation.
- PR #61 merged as `2285cb947a1c82d49f018513ed327fb74bfc6c65`; scan-result policy and four JVM tests integrated. Push/PR runs `50983021619` and `50983037037` passed unit tests and Android 14 instrumentation (22/22 each).
- PR #62 merged as `bdd5aabaa81e7416f5d83d90d7bb80a17c9e763b`; state-specific overlay TalkBack descriptions and physical-device test instructions integrated. Push/PR runs `50984283316` and `50984299247` passed unit tests, zero-retention guard, and Android 14 instrumentation (22/22 each).
- PR #63 merged as `2bc1a51e8178a98fc96bb6ef20fd0b84085769f8`; OCR duplicate-selection policy and seven JVM tests integrated. Push run `50985692551` passed; PR run `50985699098` passed on attempt 2 after a transient Maven Central HTTP 429 on attempt 1. Both successful emulator runs completed 22/22 tests.
- Integration runs `50985240166` (post-PR #62) and `50987858232` (post-PR #63) passed fast validation and Android 14 OCR (22/22); APK job skipped as expected.
- Milestone run `50980743935`: fast validation, zero-retention guard, Android 14 OCR 22/22, APK assembly, and upload passed. Artifact `irisora-debug-apk`, ID `17514958051`, ZIP size 62,717,737 bytes, expires 2027-01-05. ZIP SHA-256 `19fede3a2ccbd5faaa4763a16a96cfd6d77eaf820df3d2d995c1904c9c5f224f`. Extracted APK size 124,166,467 bytes; APK SHA-256 `7ee3d481b7c341bf716a080eec8b4a131ae5eb8d2f6785d04af5b56213322a51`, matching CI logs. ZIP integrity verified. APK package ID not independently extracted; physical-device install/runtime remains unverified.

### Current integration validation
- Integration branch: `improve/irisora-overlay-polish`, HEAD `2bc1a51e8178a98fc96bb6ef20fd0b84085769f8`.
- Post-PR #63 integration run `50987858232`: fast validation and Android 14 OCR passed; APK job skipped.
- Active feature branch: `feat/irisora-per-region-language-id`, based on `2bc1a51e8178a98fc96bb6ef20fd0b84085769f8`; current head `a752ae29480682a7f4f7ad2fcae7ef5abdc8a2ab`.
- Commits: `67eb2cc682af8abe368a575de45da472479f9c21` (bounded independent region samples), `3811643faa69cf880bda9eb8d2ff04e59bb8aa6a` (consensus policy), `259bc36034e071d943f61532bc28ef5f7af46874` (mixed Kana/Hangul ambiguity), `89202b07db17b3af8d400d2294bfc21673277f29` (script test), `0ad2edf83070e332972b33dcbe89aac40d2d8c6c` (shared normalization), `393beddffd102fcd83a56b20248b2a18ecddbbe7` (region sample tests), `48cfeba915ac841103a5e6391f28718c1655458d` (consensus tests), `ab98a386adba45435483325c298ded2a579396ac` (offline manager), `c399714455c5d456fe2ccc512daea23c94d180d4` (online manager), `d87d3dc9ba8d6c1957b8db59e421a120bee760ef` (Android fixtures), `f2cac15def499fe9f7b17858f14e9a32b52eff52` (normalized Filipino code expectations), `f70e2b55e2bc0a43f4f81b36332c9069b933acde` (TESTING.md), `4ea47a462cd12b85fdfbbc397420eb1099c7664d` (roadmap), `f91bad20efa78f1c297eb92601d3726bd894c524` (checkpoint), `9523c09d852c5b8b3305092f46a16f9e1abcb843` (Han-only fixture), `aee3e497eeda642df474c6e6ac5629093d5cddec` (status), `82e769998ad807f9cdbe4ae23c178a5a9f04e851` (mixed-script detector), `f486b4c40bd8dfb2d218a96701b84498fcfb7e7f` (source policy), `32be0b6224adf9ded7349e4ef0dceff75ef902ad` (mixed source test), `b7fbede965158549ab3e9f934b8885d0bd90be9a` and `dd8f1d3922d1bd0e8a29b526ac1ddda1e623112c` (offline/online mixed-region exclusions), `a752ae29480682a7f4f7ad2fcae7ef5abdc8a2ab` (mixed-script predicate test).
- Change in progress: page language hints use up to six evenly distributed independent OCR-region samples; each region is identified separately. A page hint requires at least two confident regions, at least 16 letters total, and unanimous language agreement. Any confident disagreement returns no page hint. Han-dominant regions remain ambiguous. Mixed Kana/Hangul regions are excluded from page consensus and do not borrow page or line hints. Offline and online managers share the consensus policy.
- Android 14 fixtures exercise Spanish, Filipino, Indonesian, French, Hindi, Japanese, mixed Spanish/French, mixed Japanese/Spanish, and Han-only ambiguity through both managers. Fresh GitHub Actions validation is pending.
- Next action: create PR for per-region language consensus, inspect push and PR CI, wait for actual results, fix failures, and merge only after required checks pass.
- Physical multilingual-comic accuracy, false-confidence rate, per-page language-ID latency, low-end device behavior, TalkBack announcements, toast visibility, overlay reactivation, MediaProjection stop/lock/rotation, and real-comic OCR accuracy remain unverified.

### Response-boundary rule
This checkpoint is a resume point, not a user handoff. Reread GODHOOD.md, ARISE.md, ROADMAP.md, and this status before the next action. Track every active run/job and resume automatically when execution is available.


## ARISE checkpoint — 2026-12-22 (current execution)

### Completed and verified
- PR #65 merged into `improve/irisora-overlay-polish` as `185699c635599f9446ed4ef1ff5e80b7a60acb34`: system-initiated MediaProjection stop cancels child scan work before capture teardown, followed by best-effort resource and UI cleanup. Push run #925 / ID `50991605836` and PR run #926 / ID `50991804349` passed. Android 14 instrumentation: 22 cases, 0 failures/errors/skips; report artifact ID `17518914381`. Physical status-chip, lock-screen, rotation, and OEM checks remain outstanding.
- PR #64 merged as `a49a3e8e94bc9084fedee4663fdf32e7bd3a0cd9`: offline and online page-language consensus now uses independent OCR regions, stricter confidence for short regions, and skips unsupported tags. Push run #930 / ID `50993520440` and PR run #931 / ID `50993529930` passed. Android 14 report artifact ID `17519168192`: 26 tests, 0 failures, 0 errors, 0 skipped; Filipino and Indonesian fixtures passed.
- Milestone run #934 / ID `50994553115` on integration commit `a49a3e8e94bc9084fedee4663fdf32e7bd3a0cd9`: **success** — unit tests, zero-retention guard, Android 14 instrumentation, APK assembly, checksum verification, and artifact upload. Android report artifact `17520672276`: 26 tests, 0 failures, 0 errors, 0 skipped.
- Verified milestone artifact: `irisora-debug-apk`, ID `17520312085`, ZIP size 62,712,092 bytes, artifact digest `eae19daf0ee42bd6c9354d0993482ff91af090bf967f4b32e054b5113f1b4b20`, expires 2027-01-05. Downloaded and ZIP-integrity-checked `app-debug.apk`: 124,166,467 bytes; SHA-256 `816a0d4aad75d058d23d4d7d7e5894280568676e88fbd8a5aafe3742db663fb4`, exactly matching the CI build log. APK contains arm64-v8a, armeabi-v7a, x86, and x86_64 libraries. The application ID/version are configured as `com.claude.webtoontranslator`, `1.0` (version code 1). Android 14 instrumentation installed and exercised the app; no physical-device installation has been performed. No standalone `apksigner` tool is installed in this environment, so separate certificate inspection is not claimed.
- Archive session branch `feature/irisora-cbz-archive-session`, current HEAD `9305df21f8fc98a360754f65d7c0c4ba3f27b93e`. The UI offers a CBZ/ZIP document picker, ephemeral ordered metadata, on-demand page decoding, and Previous/Next navigation. Archive entries are never extracted; one decoded page is active at a time; encoded page bytes are cleared after decode; no persistent URI permission is acquired.
- Archive push run #933 / ID `50994116303` passed on initial UI commit `77f6e6b75d32cef62c3170c68c5658e6491ffaee`; Android report artifact `17519453322`: 23 cases, 0 failures/errors/skips, including in-memory archive bitmap decode.
- Archive follow-up commit `3aad0aad744c0720d871ed5d9bc3e651f2533790` added cancellation-aware stream reads and JVM tests; import cleanup commit `9305df21f8fc98a360754f65d7c0c4ba3f27b93e` removed a duplicate import. Push run #936 / ID `50995606281` passed on the current head: unit tests, zero-retention guard, and Android 14 instrumentation. Report artifact `17521200668`: 23 cases, 0 failures/errors/skips. The guard scanned 55 Kotlin files and 21 reviewed settings keys. Run #935 was cancelled by the newer commit and is not a failure.

### Current branch and workflow state
- Integration branch: `improve/irisora-overlay-polish`, HEAD `a49a3e8e94bc9084fedee4663fdf32e7bd3a0cd9`.
- Latest integrated APK is run #934 / artifact `17520312085`; it contains PRs #64/#65 but does not yet contain the CBZ/ZIP studio changes from the feature branch.
- Archive feature branch: `feature/irisora-cbz-archive-session`, HEAD `9305df21f8fc98a360754f65d7c0c4ba3f27b93e`, based on `185699c635599f9446ed4ef1ff5e80b7a60acb34`.
- Archive PR has not been opened yet. Current feature code and cancellation hardening both have successful push validation; open the PR against `improve/irisora-overlay-polish`, then require the PR-event run to pass before merge.

### Exact next execution
1. Open the archive PR and inspect its mergeability/diff. If the updated integration base conflicts, merge/rebase the integration head into the feature branch and rerun CI.
2. Inspect PR-event unit tests, zero-retention guard, and Android 14 report; fix failures from logs and rebuild until green.
3. Merge only after both push and PR workflows pass. Use a merge title containing `[build-apk]` to trigger the next milestone APK build that includes the archive UI.
4. Download the new milestone artifact; verify ZIP integrity, APK size and SHA-256 against CI, package metadata/signing behavior as available, and retain the exact artifact reference.
5. Continue Phase 4 with ephemeral multi-page batch translation, then local-folder browsing. Physical picker/navigation, cancellation during a large real archive, low-end memory/performance, OEM lifecycle, and TalkBack checks remain release tasks.

### Response-boundary rule
This is a resume checkpoint, not a handoff. Do not claim background execution after a response ends. On the next ARISE action, reread GODHOOD.md, ARISE.md, ROADMAP.md, and this checkpoint before continuing.


## ARISE execution checkpoint — 2026-12-22 22:46 +08:00

### Integrated archive milestone
- PR #66 merged into `improve/irisora-overlay-polish`; integration HEAD is `ffa9cb007334597cdcbf55ce50d44626bd8eef97` (signed merge commit), titled `[build-apk] Add ephemeral CBZ/ZIP page navigation to Image Translation Studio`.
- CBZ/ZIP picker and session-only Previous/Next navigation are integrated. Archive entries are not extracted; one selected page is decoded on demand; encoded page bytes are cleared; archive URI/index/translation state remain dialog-session-only.

### Milestone workflow state
- Workflow: Validate and Build Milestone APK; run #941 / ID `51084023574`; URL https://github.com/kage049754/Webtoon-Translator/actions/runs/51084023574.
- Head branch: `feature/irisora-multi-page-ephemeral-batch`; head SHA: `ffa9cb007334597cdcbf55ce50d44626bd8eef97`.
- Initial attempt: Fast validation job `157736305545` **success** (unit tests and zero-retention guard). Android 14 instrumentation job `157737127045` **failed** before test execution because Maven Central returned HTTP 429 for `org/jspecify/jspecify/1.0.0` after the configured five-attempt retry budget. No Android test report or APK artifact was produced. This is an external dependency rate-limit failure, not a test assertion failure.
- Recovery: reran failed jobs only. Current retry job ID `157744545882` was last observed **in_progress** at 2026-12-22 22:46 +08:00; setup completed and the Android 14 instrumentation step is running. Fast validation retry job `157744548612` completed **success**. No final workflow conclusion or APK artifact is claimed yet.
- Exact next action: poll run `51084023574` and job `157744545882` for terminal status. If it fails, inspect the new job log and distinguish another Maven 429 from an actual test/build failure; rerun failed jobs only for transient repository throttling, otherwise fix the root cause and push a focused repair. If successful, verify the milestone APK artifact, download/extract when tooling permits, check ZIP integrity and APK SHA-256 against CI, and record artifact ID/size/checksum.

### Next roadmap batch
- Highest-priority next feature after the archive milestone is **ephemeral multi-page batch translation**. The new branch `feature/irisora-multi-page-ephemeral-batch` currently points at the integrated archive commit `ffa9cb007334597cdcbf55ce50d44626bd8eef97`; no batch implementation is yet present on that branch.
- Acceptance criteria: process archive pages sequentially with a strict one-decoded-page-at-a-time memory bound; use existing OCR and offline translation flows; keep page OCR/translation results only in the active studio session; expose per-page progress and cancellation; never persist a resumable queue, page images, OCR text, or translations; cancellation/close must release the active bitmap and discard all session results.
- Before implementing, reread GODHOOD.md, ARISE.md, ROADMAP.md, and this checkpoint; inspect current studio/archive APIs and add pure policy + instrumentation coverage for ordering, cancellation, and page-result cleanup. Then commit one logical batch and require real CI results.
- Physical-device picker/navigation, large-archive cancellation, memory/performance, TalkBack, and OEM lifecycle checks remain unverified.


## ARISE checkpoint — verified archive APK and batch continuation — 2026-12-22 22:48 +08:00

### Verified archive milestone APK
- Independent milestone run #940 / ID `50999001637` on `feature/irisora-ephemeral-batch-translation`, commit `ffa9cb007334597cdcbf55ce50d44626bd8eef97`: **success** for fast unit validation, zero-retention guard, Android 14 instrumentation, debug APK assembly, checksum verification, and artifact upload.
- Android instrumentation job `157448154301` passed; fast validation job `157447307418` passed; APK job `157451025516` passed.
- APK artifact `irisora-debug-apk`, ID `17521089847`, ZIP size 62,725,329 bytes, expiry 2027-01-05, ZIP SHA-256 `c3d51017d3411390aa5b21a98f90dde3f6ecb81c7efb87cd97c826a244805a3f`.
- Downloaded ZIP and verified archive integrity. Extracted `app-debug.apk`: 124,182,851 bytes; SHA-256 `f7aa92581a7c7211dd70f8ed007259fd5f3d4242268fdfe62bd89c3a9fc017e1`; matches the workflow APK checksum log. APK ZIP integrity test passed. Artifact download was independently verified in the current session.
- Downloaded artifact is available in the current tool container at `/mnt/data/irisora-debug-run-940.apk`; ZIP at `/mnt/data/irisora-debug-apk-run-940.zip`. These are working-container verification files, not a claim of physical-device installation.

### Duplicate milestone retry and checkpoint validation
- Run #941 / ID `51084023574` on branch `feature/irisora-multi-page-ephemeral-batch`, head `ffa9cb007334597cdcbf55ce50d44626bd8eef97`, initially failed Android 14 instrumentation because Maven Central returned HTTP 429 for jspecify after five retries. Unit tests and zero-retention guard passed. The failed job was rerun as job `157744545882`, but the rerun was **cancelled** after a newer checkpoint push superseded it; this is not an instrumentation assertion failure. No APK artifact was produced by run #941.
- This checkpoint commit was pushed to both feature/integration refs: `f60355e3a34cfe43ce8d4a22e53f65eec9203def`.
- Run #942 / ID `51086548576` on `improve/irisora-overlay-polish`: fast validation job `157745147630` **success**; Android 14 instrumentation job `157746299552` last observed **in_progress** at 2026-12-22 22:48 +08:00.
- Run #943 / ID `51086667145` on `feature/irisora-multi-page-ephemeral-batch`: fast validation job `157745622197` last observed **in_progress** at 2026-12-22 22:48 +08:00. Android 14 job is pending its dependency on fast validation.
- Exact next action: inspect runs #942/#943 and their jobs until terminal; read logs for any failure. If either fails only because of Maven Central 429, rerun failed jobs after confirming the root cause; otherwise repair the actual code/configuration failure. Record both terminal outcomes before starting another integration push.

### Multi-page batch implementation checkpoint
- Intended active feature branch: `feature/irisora-ephemeral-batch-translation`; it was fast-forwarded from archive commit `ffa9cb007334597cdcbf55ce50d44626bd8eef97` to checkpoint commit `f60355e3a34cfe43ce8d4a22e53f65eec9203def` without force-pushing.
- Multi-page batch implementation has **not yet been committed or verified**. The next code batch should add sequential archive-page OCR/translation, per-page progress and cancellation, session-only per-page text/bounds/results, and strict one-decoded-page-at-a-time bitmap ownership. Cancel must discard partial batch result metadata; close must release the active bitmap and all session results. No resumable queue or persistent content is permitted.
- Existing single-page OCR flow should be extracted/reused rather than duplicated. Keep the existing two-slot ML Kit translation gate; process pages sequentially and retain only page result metadata, not decoded bitmaps. Add focused policy tests and Android instrumentation for batch progress/cancellation/session cleanup before PR creation.
- No source-code changes were made in this checkpoint beyond documentation. Physical-device archive picker/navigation, large archive memory/cancellation, TalkBack, and OEM lifecycle verification remain outstanding.


### Follow-up checkpoint — duplicate validation runs — 2026-12-22 22:49 +08:00
- Run #942 / ID `51086548576`, integration branch, commit `f60355e3a34cfe43ce8d4a22e53f65eec9203def`: fast validation job `157745147630` **success**; Android 14 job `157746299552` remained **in_progress** at last observation.
- Run #943 / ID `51086667145`, duplicate feature branch `feature/irisora-multi-page-ephemeral-batch`, same commit: fast validation job `157745622197` remained **in_progress** at last observation.
- Run #944 / ID `51087068084`, active feature branch, same commit: all jobs were **cancelled** after a newer checkpoint commit superseded this run. This was supersession, not a test failure.
- Run #945 / ID `51087321999`, active feature branch, checkpoint commit `08875556c297fe3dadbc8c5abaffb9a546cc2d4f`: fast validation job `157748056390` was **queued** at last observation. This is a documentation-only checkpoint push; it is not a product-code validation result.
- Exact next action: poll #942 job `157746299552`, #943 job `157745622197`, and #945 job `157748056390` until terminal. Record the actual conclusions. Avoid another push to the same branch while these jobs are active; use the verified #940 APK milestone as the current archive APK evidence.


## ARISE execution checkpoint — PR #67 merged and milestone APK validation — 2026-12-22

### Multi-page batch translation implementation
- PR #67 merged into \`improve/irisora-overlay-polish\` as \`390dab63b3959fcfb293c5a8132f198f4943707e\` with merge title \`[build-apk] Add ephemeral multi-page archive batch translation\`.
- Feature head before merge: \`d0fa3000a2957fdd032e683167f8b237ac98e832\`; base: \`f60355e3a34cfe43ce8d4a22e53f65eec9203def\`.
- Implementation: sequentially decode and translate all CBZ/ZIP pages with the existing offline OCR and TranslationManager path; show page progress and expose cancellation; retain OCR/translation/bounds in a session-only page-index map; preserve manual OCR edits, bubble retranslation, and preferred terminology across page navigation; clear the current preview and wait for Compose to release its render lease before decoding the next page; release each session bitmap after use; discard partial results and release the active bitmap on cancellation, out-of-memory, or processing failure. No extraction, persistent queue, cloud upload, or page-content persistence.
- Added \`EphemeralBatchProgressPolicy\` and three JVM tests for empty archives, progress clamping, and completion state.
- Push validation run #949 / ID \`51089552634\`, head \`d0fa3000a2957fdd032e683167f8b237ac98e832\`: **success**. Fast validation job \`157755886403\` passed unit tests and zero-retention guard; Android 14 instrumentation job \`157756999537\` passed.
- PR validation run #950 / ID \`51090050068\`, same head: **success**. Fast validation job \`157757387510\` passed; Android 14 instrumentation job \`157758293938\` passed.
- Downloaded and inspected report artifacts: push artifact \`17559268713\` (ZIP SHA-256 \`568cb765ae37c5bb8a8957be2f54dcf6ecc65110b322aa8d2adef9f91e853343\`), PR artifact \`17560936161\` (ZIP SHA-256 \`1019a5af28e6e5d1dc186ecd510485d5696b46c02abb49e93d80a84d05a318b1\`). Both reports show Android 14 emulator tests: **27 passed, 0 failed, 0 errors, 0 skipped**. ZIP integrity passed for both downloaded report archives.
- Batch-specific runtime behavior (large-archive throughput/memory, user cancellation during OCR/model work, page-result navigation on physical devices, and OEM lifecycle) remains unverified. Do not mark the whole feature release-verified based solely on the existing OCR instrumentation suite.

### Post-merge milestone APK workflow
- Workflow run #951 / ID \`51091356936\`, URL https://github.com/kage049754/Webtoon-Translator/actions/runs/51091356936.
- Head branch \`improve/irisora-overlay-polish\`, product commit \`390dab63b3959fcfb293c5a8132f198f4943707e\`.
- Fast validation job \`157761936820\`: **success** (unit tests and zero-retention guard passed).
- Android 14 instrumentation job \`157763229687\`: **in_progress** at the last observation on 2026-12-22; APK build job is gated on this job and has not yet been reported as started. No post-batch APK artifact or checksum is available yet.
- Exact next action: poll run #951 and job \`157763229687\` to terminal. If it fails, inspect logs and reports; distinguish transient Maven Central 429 from actual test/build failure, then rerun failed jobs or repair the code. If Android instrumentation passes, wait for the milestone APK job; verify the artifact ID, ZIP integrity, extracted APK size and SHA-256 against the CI checksum log. Do not reuse the older run #940 APK as evidence for the batch feature.

### Prior CI outcomes resolved
- Run #942 / ID \`51086548576\`: **success**, including Android 14 instrumentation.
- Run #943 / ID \`51086667145\`: **failure** in fast validation due Maven Central HTTP 429 for \`org/jspecify/jspecify/1.0.0\`; not an application test assertion failure. Logs showed the configured five-attempt retry budget exhausted. Superseded by later successful validation.
- Runs #944, #946–#948 were cancelled by newer commits on the same branch and are superseded, not product test failures.
- Run #945 / ID \`51087321999\`: **success** for documentation checkpoint validation.
- Run #949 and #950 supersede the earlier branch validation attempts for the batch feature.

### Next roadmap item
- After the batch APK is verified, start session-only local-folder browsing in Image Translation Studio using the Storage Access Framework. No broad storage permission or persisted URI grant; enumerate only supported image files, natural-sort display names, decode one selected page at a time, and keep tree URI/page metadata in the active session only. Add tests for provider errors, cancellation, ordering, and cleanup.


## ARISE execution checkpoint — batch APK verified; local-folder batch underway — 2026-12-22

### Verified multi-page batch milestone APK
- Post-merge workflow run #951 / ID \`51091356936\`, product commit \`390dab63b3959fcfb293c5a8132f198f4943707e\`: **success**.
- Fast validation job \`157761936820\`: success (unit tests and zero-retention source guard).
- Android 14 instrumentation job \`157763229687\`: success.
- Milestone APK job \`157766174245\`: success (assemble debug APK, verify checksum, upload artifact).
- Artifact \`irisora-debug-apk\`, ID \`17561547896\`, ZIP size 62,741,714 bytes, ZIP SHA-256 \`06a62a3117b019265e4bb12ca9d12f6819100549fc0a536d208e73b4cd44622b\`, expiry 2027-01-05.
- Downloaded ZIP integrity: passed. Extracted \`app-debug.apk\`: 124,182,851 bytes. SHA-256 \`85260457d1e049cab0c26ea71831d6f5db75f4add871d1630e8ea83394c6baaf\`; exact match with CI checksum log. APK archive integrity passed.
- Verified APK is available in the active working container at \`/mnt/data/irisora-batch-apk-951/app-debug.apk\`; source ZIP at \`/mnt/data/irisora-batch-debug-apk-run-951.zip\`. This is the first APK artifact built from the merged multi-page batch commit. Physical-device installation and interactive batch-cancel behavior are not yet verified.
- The APK is 124,182,851 bytes; local \`aapt\`/\`apkanalyzer\` tools were unavailable, so package metadata was not independently inspected. CI checksum is the authoritative byte verification.

### Next feature: session-only local-folder browsing
- Created branch \`feature/irisora-local-folder-browsing\` from the updated integration branch.
- Current branch head \`08f15b445836006d6c7d06885dfd0ae434cee3c2\`.
- Commits:
  - \`b89d26d02d14bae6df11440efe0acfc80de8a2be\`: bounded SAF folder indexing, supported-image filter, natural filename ordering, JVM policy tests.
  - \`f2018b5ad1646ee91c65f045b276cd70d10299bb\`: allow generic provider MIME only after a filename/MIME entry has passed supported-image filtering.
  - \`6024bc816a279f2fff8af28e5397e33f2d5b12f0\`: session-only tree URI state, nested folder navigation, on-demand image decode, and no persistent URI grant.
  - \`08f15b445836006d6c7d06885dfd0ae434cee3c2\`: move folder picker to a full-width control for narrow phone usability.
- No call to \`takePersistableUriPermission\`; no broad storage permission; no file copies or caches. SAF tree URI and child metadata are held only in Compose state for the active studio session. Child enumeration is capped at 500 entries and the UI reveals 50 entries at a time.
- Push workflow run #955 / ID \`51092913102\`, head \`08f15b445836006d6c7d06885dfd0ae434cee3c2\`: fast validation job \`157767421446\` **success** (unit tests and zero-retention guard). Android 14 instrumentation job \`157768253070\` was **in_progress** at the last observation. No PR has been opened yet.
- Exact next action: poll #955 Android instrumentation to terminal. If it fails, inspect logs and repair. If it passes, add any missing provider/cancellation instrumentation coverage, inspect the complete diff, update status/roadmap on the feature branch, and open a PR to \`improve/irisora-overlay-polish\`. Do not merge until push and PR validation pass.
- Next verification targets: SAF provider root and child listing, malformed/missing columns, more than 500 children, subfolder navigation, generic MIME with supported extensions, unsupported formats, cancellation while listing/decoding, and no persisted URI permission after dialog close.

### Older run supersession
- Runs #952–#954 on \`feature/irisora-local-folder-browsing\` were cancelled by later pushes on the same branch and are superseded. Run #955 is the current head validation.


## GODHOOD invariant/performance audit checkpoint — 2026-12-22

### Active implementation batch
- Working branch: `feature/irisora-invariant-proof-followup`.
- Latest commit: `28c39edd78ba86b91ec171be32f0e2dd453d4969`.
- Parent performance branch: `perf/irisora-invariants-and-overlay`, head before follow-up `6d9fef0695eaa44d4400674555857ebeb5b0ec5a`.
- The performance branch contains earlier focused commits for diagonal overlay collision handling/cached geometry (`d141ca9a2c8267b40825f5dd39f66504a9dc2f80`), precompiled whitespace normalization (`fc4304ea8c165c050eeedfc3e134a518a85de49f`, `6fc7573c08b70c9c72b5325be643f8f406d1b4b1`), generated invariant tests (`976686a970912f732f6b1d0537fe2f0e7f760937`), and bounded OCR tile grids (`6d9fef0695eaa44d4400674555857ebeb5b0ec5a`).
- Follow-up commit `0c62910efe655ce55a9af4aa48bcac9f10a6967c` repairs integer overflow in OCR tile starts/ends and reading-order center calculation.
- Follow-up commit `28c39edd78ba86b91ec171be32f0e2dd453d4969` adds explicit large-coordinate counterexamples, generated UTF-8 byte-budget/code-point checks, and 40-page archive ordinal round-trips.
- Detailed proof sketches, preconditions, counterexamples, performance complexity changes, and remaining obligations are in `INVARIANTS.md`.

### Property/regression coverage
- Existing generated properties cover image decode sampling, conservative OCR coordinate restoration, tile coverage/count caps, reading-order permutation and clean rows, duplicate OCR script preference, natural folder comparator laws, overlay collision avoidance, capture crop bounds, and identity-based resource retirement.
- Added generated tests cover mixed Latin/CJK/emoji UTF-8 chunking, plus tile/read-order integer-overflow cases.
- Added 40 generated archive page round-trips by stable entry ordinal.
- The tests are deterministic seeded property checks. They are not a machine-checked proof; Android/ML Kit/SAF/runtime obligations remain separate.

### Counterexamples and fixes
- Tile arithmetic overflow at `Int.MAX_VALUE` dimensions with `maxEdge=1_500_000_000` and `overlap=1`: fixed using subtraction-based termination and bounded end calculation.
- Reading-order `top + bottom` overflow near `Int.MAX_VALUE`: fixed by Double center arithmetic and Long overlap/height arithmetic.
- High-overlap tile grids exhausted CI heap in run #970 / ID `51099291314`; bounded tile count to 4,096 before allocation. Follow-up run #975 / ID `51100356290` passed fast validation and Android 14 instrumentation; milestone APK was skipped.
- A separate first audit branch (`feature/irisora-invariant-property-audit`, commit `fa46817c3fd1227a94975d6f287de2d0fcb68c41`) failed compilation because its duplicate generated test used unsupported `java.util.Random.nextInt(origin,bound)` overloads. It is superseded by the Kotlin-Random property suite on the active follow-up branch and is not the merge candidate.

### Current CI state
- Run #978 / ID `51101829399` on the bounded-tile parent commit was cancelled by the next push; superseded.
- Run #979 / ID `51101898955`, head `0c62910efe655ce55a9af4aa48bcac9f10a6967c`: fast-validation job `157799054329` was in progress at last observation.
- Run #980 / ID `51102120201`, head `28c39edd78ba86b91ec171be32f0e2dd453d4969`: queued at last observation; no jobs returned yet.
- No APK artifact has been produced by this invariant audit. The next action is to inspect #979 and #980 to terminal, diagnose logs on any failure, and verify the PR-head checks after opening a PR to `improve/irisora-overlay-polish`.
- Existing #975 success validates the parent performance branch commit, not the new overflow/UTF-8/archive follow-up changes.

### Performance and deletion truth
- Overlay neighbor geometry no longer rebuilds per frame: redraw is linear in item count; recomputation on item/size changes remains quadratic. Regex compilation is reused; pathological OCR tile grids are capped. No end-to-end 100× benchmark is claimed.
- No arbitrary half-codebase deletion was made. The existing evidence-based 134-line unused-path removal is documented above; new deletion candidates remain unverified pending call-graph and Android entry-point analysis.

### Exact resume action
1. Poll workflow #979 / job `157799054329`, then #980 and all resulting jobs.
2. If unit tests fail, use the exact test/log failure, patch only the failing invariant, commit, and rebuild.
3. When current branch checks pass, inspect the complete diff and open PR against `improve/irisora-overlay-polish`; wait for PR fast validation and Android 14 instrumentation.
4. Update this checkpoint with terminal results and then continue the remaining roadmap proof obligations. Physical-device verification is not complete.


- Repository inventory at this checkpoint: 67 production source files (372,369 bytes), 51 test files (137,571 bytes); 37 of 40 policy-like production modules have focused matching tests. The three Android-bound importers still need provider/bitmap ownership instrumentation and are not claimed proven.


### CI repair log — invariant audit
- Run #980 / ID `51102120201` failed fast validation because the reading-order overflow helper was inserted twice and its overlap threshold retained a Float type after the ratio changed to Double. Logs named duplicate `center` overloads and type mismatch. Corrected in `d39e26cb9bef6c405f866b9e2deba73e15b4f113`.
- Run #981 / ID `51102499037` failed fast validation because the two near-Int.MAX counterexample tests were duplicated in `GeneratedPolicyInvariantTest`. Logs identified both conflicting overloads. Removed the duplicate declarations in `c6c1550b9b4e3d04567c4d06d7410d8978f9e6e0`.
- Run #979 / ID `51101898955` was cancelled by a newer push and is superseded.
- Run #982 / ID `51102910466`, head `c6c1550b9b4e3d04567c4d06d7410d8978f9e6e0`: fast-validation job `157802579965` was running `Run unit tests` at the last observation. Exact next action: wait for terminal state; inspect unit-test logs and fix any new failure before opening the PR.
- Run #975 / ID `51100356290` remains a successful validation of the bounded-tile/property-test parent commit only; it does not validate the later overflow, UTF-8, or archive round-trip additions.


## Indexed overlay geometry performance batch — 2026-12-22

- Candidate branch: `perf/irisora-overlay-neighbor-index`.
- Source head: `1d5eb593a86c098508f3bc8456e2ec29c043a7e7`.
- Added `OverlayReplacementBoundsPolicy.expandAll`: four sorted edge indexes find the nearest separated neighbor for each side in O(log n) per OCR box after O(n log n) sorting. This replaces repeated full-neighbor scans and per-box neighbor-list materialization.
- `TranslationOverlayView.updateReplacementRects` now converts OCR rectangles to bounds once, calls the batch policy, and maps results to cached `RectF` values. Geometry remains outside `onDraw`; redraw is linear in item count.
- Added seeded equivalence properties against the old single-box scan for 300 generated inputs and a 2,000-box case. The old scan remains as the test oracle for now.
- Push run #986 / ID `51103843275`, source head `1d5eb593a86c098508f3bc8456e2ec29c043a7e7`: fast validation job `157805898459` **success**. JVM unit tests completed with `BUILD SUCCESSFUL`; zero-retention guard passed (59 Kotlin files, 21 reviewed settings keys).
- Android 14 instrumentation job `157807028750` was **in_progress** at last observation. No APK artifact is configured for this ordinary push.
- The ancestor invariant-audit run #982 / ID `51102910466`: fast validation job `157802579965` **success**; Android 14 instrumentation job `157803829282` remained **in_progress** at last observation.
- Runs #983–#985 were cancelled by later pushes and are superseded.
- Exact next action: poll #986 Android job `157807028750` and ancestor run #982 Android job `157803829282` to terminal; inspect logs on failure. If latest checks pass, open one PR from `perf/irisora-overlay-neighbor-index` to `improve/irisora-overlay-polish`, then wait for PR validation.
- Performance remains unbenchmarked on a physical device; do not claim a 100× wall-clock speedup. The proven change is the algorithmic complexity and allocation reduction.


### Bitmap ownership failure-path fix
- Found an OOM counterexample in `ImageSessionImporter.applyOrientation`: a source bitmap had already been decoded, but `Bitmap.createBitmap` could throw before the source was recycled.
- Added `createBitmapWithSourceCleanupOnOutOfMemory`, used by the shared EXIF orientation helper for both normal images and archive pages; it recycles the source then rethrows the original `OutOfMemoryError`.
- Added Android instrumentation that injects the OOM and asserts the source bitmap is recycled.
- Commit: `bb12eb0e85fb1b0f61e559e4a2c1c87235fdc2f6`.

### Latest validation checkpoint
- PR #72 is open: `https://github.com/kage049754/Webtoon-Translator/pull/72`, base `improve/irisora-overlay-polish`, head `bb12eb0e85fb1b0f61e559e4a2c1c87235fdc2f6`, mergeable.
- Push run #987 / ID `51105005670`: fast validation job `157810011733` **success**; Android 14 job `157811003380` was running at last observation.
- PR run #988 / ID `51105025930`: fast validation job `157810009154` **success**; Android 14 job `157811541045` was running at last observation.
- Both fast jobs ran the JVM suite and zero-retention guard; push log confirms 59 Kotlin files scanned and 21 reviewed settings keys.
- Run #986 / ID `51103843275` was superseded by the OOM cleanup follow-up while its Android job was still running. The earlier ancestor run #982 / ID `51102910466` completed successfully: Android 14 instrumentation 27/27 passed, 0 skipped, 0 failed.
- Exact next action: poll both #987 and #988 Android jobs to terminal; inspect failure logs if either fails. Merge PR #72 only after the PR checks pass.
- No APK has been produced for this batch. After merge, trigger the milestone APK workflow with the repository's `[build-apk]` commit convention and verify the artifact/checksum before claiming a distributable build.

## ARISE checkpoint — invariant/performance PR validation (2026-12-23)

### Completed CI verification
- PR: #72 — https://github.com/kage049754/Webtoon-Translator/pull/72
- Branch: `perf/irisora-overlay-neighbor-index`.
- Source implementation commit: `bb12eb0e85fb1b0f61e559e4a2c1c87235fdc2f6`.
- Documentation-only checkpoint commit: `9e332142a2be73bfc6155bdf03c10ebb5bc88a29`; it changes only `IMPLEMENTATION_STATUS.md`. No workflow runs were returned for this docs-only commit.
- Push run #987 / ID `51105005670`: **success**. Fast validation job `157810011733` passed JVM unit tests and the zero-retention guard; Android 14 instrumentation job `157811003380` passed.
- PR run #988 / ID `51105025930` on source commit `bb12eb0e85fb1b0f61e559e4a2c1c87235fdc2f6`: **success**. Fast validation job `157810009154` passed JVM unit tests and the zero-retention guard; Android 14 instrumentation job `157811541045` passed with `BUILD SUCCESSFUL`.
- PR run #988 uploaded Android instrumentation report artifact `irisora-android-test-results`, ID `17568515746`, SHA-256 `81fc005710230b592c08dd4022046fef3305cadfebd9f757ea07e1f55c773655`; expires 2027-01-05.
- Both runs' milestone APK jobs were skipped. No APK artifact was produced by this batch.
- PR #72 was confirmed open, with no submitted reviews or unresolved review threads at the last metadata read. The docs-only checkpoint commit changes no source or workflow files; the latest source commit has successful push and PR validation.

### Exact next actions
1. Merge PR #72 into `improve/irisora-overlay-polish`.
2. Trigger the milestone APK workflow using the repository's `[build-apk]` convention; wait for assembly, verify the APK archive and SHA-256, and record the artifact link.
3. Continue roadmap proof obligations: SAF provider instrumentation, archive cancellation/byte clearing, HTTP/archive boundary properties, OCR language consensus/cancellation interleavings, physical-device memory/frame-time benchmarks, TalkBack, and runtime zero-retention verification.

### Verification boundaries
- The seeded tests and proof sketches cover deterministic policies only; they are not machine-checked formal proofs.
- Android 14 instrumentation has executed successfully for this batch. Physical-device behavior, real-world OCR accuracy, low-memory recovery, TalkBack, frame-time, and battery remain unverified.
- The overlay geometry change proves O(n log n) recomputation and O(n) result allocation versus the prior O(n²) scan/list construction; it does not establish a 100× wall-clock speedup.
- No arbitrary 50% code deletion was performed. Continue removing only code shown unreachable by call-site/resource/manifest evidence and verified by tests.


## Merged invariant/performance milestone — APK build requested (2026-12-23)

- PR #72 merged: https://github.com/kage049754/Webtoon-Translator/pull/72
- Merge commit: `bbce594fd141f46c87d70759e6118f1c7a3b4a52`.
- Source PR validation: run #987 / ID `51105005670` and PR run #988 / ID `51105025930` both **success**; JVM tests, zero-retention guard, and Android 14 instrumentation passed.
- Android report artifact from #988: `irisora-android-test-results`, ID `17568515746`.
- Roadmap checkpoint commit: `f5d891698a63e0cb3adef3f63af21d00969ac778`.
- This status commit is intentionally tagged `[build-apk]` to trigger the post-merge milestone APK workflow.
- Milestone APK workflow run #995 / ID `51108601182`: **success**.
- Fast validation job `157822601452`: success; unit tests and zero-retention guard passed.
- Android 14 instrumentation job `157823896025`: success.
- Milestone APK job `157827353927`: success; assemble, checksum verification, and artifact upload passed.
- Artifact `irisora-debug-apk`, ID `17568349816`, ZIP size 62,758,519 bytes, ZIP SHA-256 `e40741890bb9912f7c312bb5dc74dd96b9109aa2e068e4f69ad08687ff48a7f6`, expiry 2027-01-05.
- Extracted `app-debug.apk`: 124,215,619 bytes; SHA-256 `870cca44a55850908c259eef0d0759f6a367650db5930f904ec134edca6c81e0`. Downloaded ZIP integrity and extracted APK archive integrity passed; APK hash exactly matches CI checksum log.
- Download: https://github.com/kage049754/Webtoon-Translator/actions/runs/51108601182/artifacts/17568349816
- Verified runtime status: APK assembled and integrity-checked; physical-device installation/interaction is not yet verified.
- Next implementation after APK verification: resume `feature/irisora-local-folder-browsing`; run #955 / ID `51092913102` is now confirmed **success** for both fast validation and Android 14 instrumentation (the earlier status note showing Android instrumentation in progress is superseded). Add the missing controllable SAF provider instrumentation, inspect/rebase against the merged base, open a PR, and validate it.
- Remaining invariant work: HTTP response boundary generation, archive limit combinations, OCR language consensus and cancellation interleavings, archive encoded-byte clearing, physical-device memory/frame-time/battery benchmarks, TalkBack, and runtime zero-retention verification.


### SAF provider instrumentation follow-up — active
- Branch: `test/irisora-saf-provider-instrumentation`.
- Latest source/test commit: `0b1dd4fa4c320f25fc53f0624bbe46e3a8cfe0d6`.
- Added a test-only exported ContentProvider fixture in the androidTest manifest; fixture configuration and observation use ContentResolver IPC so test control does not depend on static state being shared across the instrumentation and provider processes.
- Added Android instrumentation for root/child null cursors, provider exceptions, missing required columns, 500/501 entry boundary, nested document IDs, cancellation-signal propagation, and absence of persisted URI grants.
- Run #1004 / ID `51109784143`: fast validation job `157826772911` **success**; its Android 14 job `157828144998` was superseded while running by a safety improvement that bounds the test provider's cancellation wait. It is cancelled/superseded, not a test failure.
- Latest push run #1007 / ID `51110863629`: fast validation job `157830602603` **in_progress**, currently running `Run unit tests`; Android 14 job is gated behind fast validation and has not yet been created.
- Superseded runs #999 / ID `51109086828`, #1000 / ID `51109165615`, and #1004 / ID `51109784143` are not failures of the final source head.
- Exact next action: poll run #1007/job `157830602603`; inspect fast-validation and Android instrumentation logs on failure, fix the provider/test boundary, and rebuild. If both pass, inspect the complete branch diff and open a PR against `improve/irisora-overlay-polish`; wait for PR fast validation and Android 14 instrumentation before merge.


## ARISE automation checkpoint — SAF overflow PR verification (2026-12-23)

### Governance and repository inspection
- Read the complete canonical `GODHOOD.md` and `ARISE.md` on `improve/irisora-overlay-polish`, plus the current `ROADMAP.md`, this status file, and relevant repository architecture/testing material.
- The canonical governance filename is `GODHOOD.md`; there is no `GODHOOD_MODE.md` or root `AGENTS.md` on this branch.
- Integration branch head at inspection: `38a414bdb28205646965cd1f05c6e204468d7241`.
- Latest integration push run #1011 / ID `51111271325`, same head: **success**. Fast validation job `157832097910` passed JVM tests and zero-retention guard; Android 14 emulator job `157833344835` passed. Milestone APK job `157836319754` was **skipped**; no APK was produced by this run.
- Current open PR #71: https://github.com/kage049754/Webtoon-Translator/pull/71, head `c65a8c0ae281470826a714eb7e4e1f8d9e36d39d`, base `improve/irisora-overlay-polish`. It makes a 500-child SAF listing return a visible truncation state rather than throwing, and retains root/path in session state while listing is in progress.
- PR #71 push run #973 / ID `51100267659`: **success**. Fast validation job `157793263423` passed; Android 14 emulator job `157794535531` passed.
- PR #71 run #974 / ID `51100283014` initially failed fast validation job `157793314340`. Retrieved logs identify Maven Central HTTP 429 for `org/jspecify/jspecify/1.0.0`; the Gradle retry budget was exhausted. This is an external dependency-rate-limit failure, not an application assertion. Android and APK jobs were skipped due to the fast-job failure.
- Rerun of failed job was accepted. Run #974 attempt 2 is **in_progress**; replacement fast-validation job `158163268229` was observed in progress at Gradle setup. It has not yet produced a terminal result.
- PR #71 source diff currently touches `ImageTranslationStudioDialog.kt`, `LocalFolderEntryPolicy.kt`, and `LocalFolderSessionImporter.kt`. Existing folder-policy tests are present, but this PR does not add a dedicated unit test for the new `LocalFolderListing.isTruncated` result; the separate SAF provider instrumentation branch includes a 500/501 boundary test and must be checked against this exact implementation before relying on it.

### Next exact actions
1. Poll run #974 / job `158163268229` to terminal. If Maven Central 429 recurs, inspect the new log and retry only after confirming the transient cause; if a code/test failure appears, repair it.
2. Re-read PR #71 checks and mergeability after the rerun. Merge only after both fast validation and Android 14 instrumentation on the PR head are successful.
3. Rebase/compare the SAF provider instrumentation work on `test/irisora-saf-provider-instrumentation` (source head `0b1dd4fa4c320f25fc53f0624bbe46e3a8cfe0d6`) against the latest integration base. Its prior checkpoint reported run #1007 / ID `51110863629`, fast job `157830602603` in progress; re-check remote state before proceeding.
4. Add/retain provider instrumentation for null cursors, provider exceptions, missing columns, 500/501 truncation, nested IDs, cancellation-signal propagation, and absence of persisted URI grants. Open/validate a PR only after full diff review.
5. Preserve zero-retention: tree URI and folder metadata stay in active Compose session memory; never call `takePersistableUriPermission`, copy/extract source pages, or persist page metadata.
6. No new APK is claimed for run #1011 or PR #71. The last separately verified milestone APK remains run #995 / artifact `17568349816`; it predates later SAF and invariant changes. Physical-device SAF/provider behavior remains unverified.

### Current operation state
- Completed: repository/governance inspection, current CI/PR inspection, failed-run log diagnosis, failed-job rerun request.
- Running: PR #71 rerun, workflow #974 attempt 2, job `158163268229`.
- Pending: PR #71 merge decision; SAF provider instrumentation rebase/PR validation; subsequent roadmap work.


### Follow-up — retry results and stale-branch reconciliation (2026-12-23)
- PR #71 run #974 attempt 2: fast-validation job `158163268229` **success**; unit tests and zero-retention guard passed. Android 14 emulator job `158164055730` was **queued** at the last observation and is not yet verified.
- SAF provider instrumentation push run #1007 / ID `51110863629`, attempt 2: fast validation job `158163948307` **success**; Android 14 emulator job `158163945879` is **in_progress**. Its first attempt failed because Maven Central returned HTTP 429 for `org/jspecify/jspecify/1.0.0`; retrieved logs show dependency resolution failure, not a test assertion.
- Branch comparison against the latest integration checkpoint `1fa5c9dcdf1d4c80ac9ce2e10dfdc3e9897e0b0a`: PR #71 head `c65a8c0ae281470826a714eb7e4e1f8d9e36d39d` is **2 commits ahead / 9 behind** (diverged; merge base `5feae33a561b4374826bc5c0b6265f01c9cd366f`). Do not assume it is current merely because the earlier PR metadata reported mergeable.
- The SAF provider instrumentation branch head `0b1dd4fa4c320f25fc53f0624bbe46e3a8cfe0d6` is **9 commits ahead / 7 behind** integration (merge base `741b00faf83e52d9d983d1b6550ceb146fd619c1`); its source diff is confined to the test manifest and two new androidTest files, so it can be transplanted onto the latest integration base without overwriting production changes.
- Important compatibility finding: `LocalFolderSessionImporterAndroidTest.acceptsExactlyFiveHundredEntriesAndRejectsFiveHundredAndOne` on the provider-instrumentation branch asserts that 501 entries throw `LocalFolderLimitExceededException`. PR #71 intentionally changes the API to `LocalFolderListing(entries, isTruncated)`; after integrating PR #71, update this test to assert 500 retained entries and `isTruncated == true` for 501 provider rows. Keep the exactly-500 case `isTruncated == false`. This is required to avoid preserving obsolete test expectations.
- No source merge has been performed. Do not merge PR #71 until its Android 14 PR-head job succeeds and the stale-base reconciliation is resolved. Rebase/transplant the provider instrumentation onto the current integration head and update its boundary assertions before opening its PR.

### Exact resume state
1. Poll PR #71 run #974 / Android job `158164055730` to terminal.
2. Poll provider-instrumentation run #1007 attempt 2 / Android job `158163945879` to terminal; inspect logs on any failure.
3. Reconcile PR #71's 9-commit base divergence without force-pushing. Preserve current integration changes and the 500/501 truncation contract; validate the final merged candidate.
4. Rebase/transplant the provider instrumentation test-only changes onto the resulting integration head and update the 500/501 test to the new listing result contract.
5. Re-run fast validation and Android 14 instrumentation for the final PR head before merge. No new APK is produced by these ordinary validation runs.


## ARISE execution checkpoint — SAF instrumentation and HTTP response bounds (2026-12-23)

### Completed integration change
- PR #71 was merged into `improve/irisora-overlay-polish` as `fa3793f4a270acd3d9a4a77e4d6e457d853497a7`.
- The 500-entry SAF folder cap now returns `LocalFolderListing(entries, isTruncated)`; oversized folders remain navigable and no more than 500 provider rows are retained.
- Post-merge run #1021 / ID `51269512043`: fast validation job `158370673874` **success**; Android 14 instrumentation job `158371549737` **success**. The Android log confirms 28 tests completed, 0 skipped, 0 failed. Report artifact ID `17636023613`.
- The milestone APK job for this run was skipped; this merge did not produce a new APK.

### SAF provider instrumentation — corrected source head under validation
- Branch: `test/irisora-saf-provider-instrumentation-rebased`.
- Latest source head: `3d7a6cfdde8b723d178bbfb6c9c733ebfb1c4b85`; branch is 5 commits ahead and 0 behind the integration head used at creation (`fa3793f4a270acd3d9a4a77e4d6e457d853497a7)).
- Four test/documentation files were added: the androidTest manifest provider registration, `FakeSafDocumentsProvider.kt`, `LocalFolderSessionImporterAndroidTest.kt`, and the SAF section in `TESTING.md`.
- Coverage: root display-name lookup; null root/child cursors; provider exceptions and missing required columns; exactly 500 rows (`isTruncated == false`); 501 rows (500 retained, `isTruncated == true`); nested document IDs; cancellation-signal propagation; and no persisted URI grant.
- Initial run #1026 / ID `51269885358` failed at Android-test Kotlin compilation. The log identified three test-fixture defects: a non-exhaustive `when` missing `NULL_CURSOR`, and two invalid `toTypedArray()` calls on projection arrays. These were fixed in commit `3d7a6cfdde8b723d178bbfb6c9c733ebfb1c4b85`.
- Corrected push run #1030 / ID `51270813781`: fast validation job `158374907825` **success** (unit tests and zero-retention guard); Android 14 job `158375656379` **in_progress**, currently running `Run multilingual OCR fixtures on Android 14`. No terminal emulator result or PR validation exists yet.
- Do not mark this item complete or open the PR until Android 14 instrumentation on the corrected source head passes. On failure, inspect job `158375656379` logs, correct the exact failure, commit, and wait for a new push run. If it passes, review the full diff and open a PR against `improve/irisora-overlay-polish`; then wait for both PR checks before squash-merging.

### HTTP response byte-cap boundary — independent branch under validation
- Branch: `fix/irisora-http-response-strict-read-cap`.
- Latest source/test head: `ab0787467951eb31f1b49ed934374def05b3592f` (two commits ahead of `fa3793f4a270acd3d9a4a77e4d6e457d853497a7`, no base divergence).
- `BoundedHttpResponseReader` now requests at most the remaining byte budget plus one sentinel byte before rejecting an oversized provider response, instead of consuming a full 4 KiB buffer beyond the cap.
- Added tests for exact multibyte UTF-8 limits, short reads, rejection after exactly one sentinel byte, oversize responses, and non-positive limits.
- Push run #1029 / ID `51270565924`: fast validation job `158374097635` **success** (JVM unit tests and zero-retention guard); Android 14 job `158374925566` **in_progress**, currently running `Run multilingual OCR fixtures on Android 14`. No terminal emulator result or PR validation exists yet.
- After Android 14 passes, review the two-file diff and open a PR against `improve/irisora-overlay-polish`; wait for both PR checks before squash-merging. On failure, inspect the Android job logs and repair only evidenced issues.

### Exact current operation state and resume sequence
1. Poll run #1030 / Android job `158375656379` on `3d7a6cfdde8b723d178bbfb6c9c733ebfb1c4b85`. Its fast job is already **success**.
2. Poll run #1029 / Android job `158374925566` on `ab0787467951eb31f1b49ed934374def05b3592f`. Its fast job is already **success**.
3. For either failure, retrieve that job's logs, fix the underlying code/test issue, commit to its existing branch, and verify a new push run.
4. For each passing branch, inspect the complete diff, open a PR to `improve/irisora-overlay-polish`, verify PR fast validation and Android 14 instrumentation, then squash-merge with the observed expected head SHA.
5. After both merges, update `ROADMAP.md` to close only the verified tasks and add the exact PR/run/artifact evidence. Update this status with merge hashes and terminal CI states.
6. Trigger a post-merge milestone APK with a commit subject containing `[build-apk]`. Verify Android tests, APK assembly, checksum, artifact upload, downloaded ZIP integrity, extracted APK integrity and SHA-256 before claiming a current APK.
7. Next implementation after these batches: add Android instrumentation for `ImageSessionImporter` ownership transfer, cancellation at the `withContext` return boundary, EXIF fallback, and bitmap recycling. Keep archive cancellation/encoded-byte clearing and physical-device checks outstanding until independently tested.

- No CI process is assumed to continue in the background after a response ends. These run/job IDs and statuses are the exact resume points from this checkpoint.


### Follow-up — HTTP byte-cap PR opened; provider instrumentation rerun active (2026-12-23)
- HTTP response-boundary push run #1029 / ID `51270565924`: **success**. Fast validation job `158374097635` passed JVM tests and the zero-retention guard. Android 14 job `158374925566` passed; log confirms 28 tests completed, 0 skipped, 0 failed. Android report artifact `irisora-android-test-results`, ID `17636457314`, SHA-256 `dffb9c695233cf74c52686c2576366803ba0873b1272abbb83b2df6d47fa4082`.
- Opened PR #74: https://github.com/kage049754/Webtoon-Translator/pull/74, title “Stop HTTP response reads at the configured byte cap”. Head `ab0787467951eb31f1b49ed934374def05b3592f`; base `improve/irisora-overlay-polish` at `ce0b4a0833747f89f38fb59cdd8696e996928c60`. The PR is confirmed mergeable. PR run #1031 / ID `51271579137`; fast validation job `158377387030` is currently **in_progress** at unit tests; Android job is gated behind it. Do not merge until both PR checks pass.
- SAF provider instrumentation corrected push run #1030 / ID `51270813781`: fast validation job `158374907825` **success**; Android 14 job `158375656379` remains **in_progress** at `Run multilingual OCR fixtures on Android 14`. The first compile-failure run #1026 / ID `51269885358` is superseded by the corrected head and must not be treated as the final result.
- Exact next actions: poll #1030 / job `158375656379` and #1031 / job `158377387030` plus its dependent Android job. Read terminal logs on failure. Open provider PR only after run #1030 passes; verify both PR checks and squash-merge both changes with the exact current head SHAs. Then update the roadmap and request a verified post-merge APK using the `[build-apk]` commit convention.


### Follow-up — SAF instrumentation crash diagnosis and corrected build head (2026-12-23)
- Android 14 run #1030 / ID `51270813781`, job `158375656379`, failed after test provider process initialization. Its uploaded report artifact `irisora-android-test-results`, ID `17637060744`, includes the class report and crash log.
- The report shows `LocalFolderSessionImporterAndroidTest.cancellingFolderEnumerationCancelsTheProviderQuery` failed at process startup; the provider process crashed with `NoClassDefFoundError: kotlin.enums.EnumEntriesKt` from `FakeSafDocumentsProvider$Mode.<clinit>`. The process crash prevented the cancellation assertion from being meaningfully evaluated; do not classify it as a confirmed importer cancellation regression.
- Replaced the test fixture's Kotlin enum with string constants in commit `f00b7324bf7a4ffbc23ab9c06719e18e7591aa73` to avoid an enum-entries runtime helper not packaged in the instrumentation APK.
- A follow-up source review caught that the shared mode property still used the removed enum type. Corrected it to `String` in commit `d2072e9bd89e08dff9d5c99ded4e5810f5afc0b5`; this is the current provider branch head.
- Corrected push run #1033 / ID `51272270151` is **pending** at the last observation; its job list has not yet been created. Run #1032 / ID `51272043181` was triggered by the intermediate commit and is superseded by the final source head; do not use it as evidence for the final branch state.
- HTTP cap PR #74 run #1031 / ID `51271579137`: fast validation job `158377387030` **success**; Android 14 job `158378295038` remains **in_progress**. PR #74 head is `ab0787467951eb31f1b49ed934374def05b3592f`; base integration checkpoint was `ce0b4a0833747f89f38fb59cdd8696e996928c60`. The PR is open and mergeable; do not merge until Android 14 PR validation is terminal and successful.
- Exact next actions: wait for run #1033's fast and Android jobs; on failure inspect logs and patch the current head. Continue polling PR #74 run #1031's Android job; on success merge PR #74 with the observed head SHA, otherwise fix the failure and revalidate. Then open the SAF PR only after run #1033 passes, and wait for both PR checks.


### Follow-up — Java SAF provider fixture and current Android 14 run (2026-12-23)
- Latest SAF source branch: `test/irisora-saf-provider-instrumentation-rebased`.
- Latest branch head: `ae1a828931c4be045c06bca8c103bac19fd441b1`.
- Run #1040 / ID `51276503119`: fast validation job `158393566379` **success** (JVM unit tests and zero-retention guard); Android 14 job `158394478466` **in_progress**, at step `Run multilingual OCR fixtures on Android 14`. Kotlin test compilation passed after converting the fake SAF provider to Java and changing Java Row constructor calls to positional arguments. No Android assertion outcome is available yet.
- The prior run #1039 / ID `51275485964` failed at test compilation due to four named arguments passed to Java Row constructors; corrected in `ae1a828931c4be045c06bca8c103bac19fd441b1`. Do not use #1039 as evidence for the current source head.
- Earlier #1036 / ID `51274098012` failed at test compilation because the Kotlin provider component required Kotlin runtime classes in its app process. The attempted explicit androidTest runtime dependencies did not solve that packaging issue. Current provider is Java-only and the ineffective dependency workaround was removed.
- The SAF branch currently contains only test/documentation changes: `TESTING.md`, `app/src/androidTest/AndroidManifest.xml`, Java `FakeSafDocumentsProvider.java`, and Kotlin `LocalFolderSessionImporterAndroidTest.kt`. No app production code was changed.
- The branch is currently 13 commits ahead and 4 behind `improve/irisora-overlay-polish`; latest comparison reports divergence. After run #1040 reaches a terminal state, first merge/rebase the current integration branch into the SAF feature branch (resolve any TESTING.md overlap carefully), rerun fast and Android 14 validation on that rebased head, then open a PR and wait for both PR checks before merge.
- Previously merged PR #71 and PR #74 remain integrated. PR #74 merge commit `2889b663e096d9eca077174a24ff00721b97d693` has passed post-merge run #1035 (JVM, zero-retention, and Android 14). APK job was skipped; no new APK is verified.
- Exact resume action: poll run #1040 / job `158394478466`. On failure retrieve the Android test log/report and fix only the evidenced error. On success inspect test count/report and cancellation signal assertion, rebase onto latest integration, rerun, then open and validate the SAF PR. Keep APK generation/checksum/artifact verification outstanding.



## ARISE execution checkpoint — SAF provider retry and clean integration branch (2026-12-23)

### Failure diagnosis and retry
- Original SAF branch head `ae1a828931c4be045c06bca8c103bac19fd441b1`, push run #1040 / ID `51276503119`.
- Fast validation job `158393566379` passed JVM tests and the zero-retention guard.
- First Android 14 job `158394478466` failed during Gradle dependency resolution, before instrumentation assertions ran: Maven Central returned HTTP 429 for `org/jspecify/jspecify/1.0.0/jspecify-1.0.0.pom`. Gradle logged repeated HTTP 429 responses and exhausted five retries. This is an external repository rate-limit failure, not an observed test failure. No Android report artifact was uploaded.
- Retried only the failed Android job using GitHub's failed-job retry operation. Retry job `158399299251` is **in_progress** at `Run multilingual OCR fixtures on Android 14`; fast job `158399300587` remains **success**. Workflow run #1040 / ID `51276503119` has reopened as **in_progress**. Re-check this exact job and fetch its logs only after terminal status.

### Clean feature branch rebuilt from current integration
- Created `test/irisora-saf-provider-coverage-current` directly from current integration head `dfd537b2eca7a43e96657c8d0e0df2ccd6c6b596`.
- Latest source head: `3f407f7dbb4bf4184844a98e7e3e9a9c2abe563e`.
- Four intended files only: test AndroidManifest provider registration, Java-only fake SAF provider, Kotlin Android instrumentation, and the append-only SAF section in TESTING.md. Compared with the integration branch: 4 commits ahead, 0 behind; four files changed, no production source changes.
- The tests assert root display-name lookup; null root/child cursors; provider exceptions and missing columns; exactly 500 rows with `isTruncated == false`; 501 rows retaining 500 and `isTruncated == true`; nested document IDs; CancellationSignal propagation; and no persisted URI grant.
- Push workflow run #1041 / ID `51278445429` is **in_progress**. Fast validation job `158399930897` is **in_progress** at the latest observation; Android 14 is gated behind it. Poll this run and use its final branch-head checks as the authoritative validation for the clean branch.

### Exact next actions
1. Poll retry run #1040 / job `158399299251`. If it passes, inspect the actual Android test report and count; if it fails, inspect terminal logs and classify infrastructure versus test failure.
2. Poll clean branch run #1041 / ID `51278445429`, beginning with fast job `158399930897`, then Android 14. The clean branch is the PR candidate; do not open a PR until both checks pass.
3. Open a PR from `test/irisora-saf-provider-coverage-current` to `improve/irisora-overlay-polish`; verify both PR checks and squash-merge using the current expected head SHA only after both pass.
4. Update the SAF roadmap checkbox and status only after merged PR and post-merge CI pass. Keep physical third-party DocumentsUI/provider and removable/cloud-storage behavior explicitly unverified.
5. Then implement the next unfinished privacy/lifecycle batch: Android instrumentation for ImageSessionImporter ownership transfer, cancellation at the dispatcher-return boundary, EXIF fallback, and bitmap recycling. Keep archive cancellation/encoded-byte clearing and physical-device profiling open.
6. No APK has been produced by the current SAF runs. After the SAF merge, trigger the next meaningful milestone with a commit subject containing `[build-apk]`; verify Android tests, APK assembly, artifact download, ZIP integrity, APK integrity, and SHA-256 before sharing a download link.

This checkpoint supersedes earlier stale SAF branch names and run states above. No process is assumed to continue after this response runtime ends.



### Follow-up — Android 14 isolated SAF cancellation regression and fix (2026-12-23)
- Android 14 retry of run #1040 / ID `51276503119`, job `158399299251`: terminal **failure** after executing the instrumentation suite; retry-helper and unit/zero-retention fast job `158399300587` **success**.
- Downloaded Android report artifact `irisora-android-test-results`, ID `17638534310`, size 187,009 bytes, ZIP SHA-256 `206f01b956a90a4ca27176fd17b135fa388bc3bdd1267b985a9aca24ec8029eb`. Parsed JUnit XML: **34 tests, 1 failure, 0 errors, 0 skipped**. The sole failure was `LocalFolderSessionImporterAndroidTest.cancellingFolderEnumerationCancelsTheProviderQuery`; its Binder stack shows Android `OperationCanceledException` escaping from `ContentResolver.query` at `LocalFolderSessionImporter.kt:128`. The other five SAF tests passed, including the 500/501 boundary and grant non-persistence. This is a real cancellation exception-translation defect, not the earlier Maven 429.
- Fixed in clean candidate branch `test/irisora-saf-provider-coverage-current`, commit `c91ea1e48fa1fe7798f41dec763a9178de787d9d`: catch Android's platform `OperationCanceledException`, re-check the coroutine context with `ensureActive()` so an actually cancelled Job rethrows a proper coroutine `CancellationException`; if the provider cancels while the Job remains active, wrap it as an `IOException`. This preserves structured cancellation and safe provider errors.
- Push workflow run #1042 / ID `51279334596` on head `c91ea1e48fa1fe7798f41dec763a9178de787d9d`: fast validation job `158402899626` **success** (retry-helper tests, JVM unit tests, zero-retention guard); Android 14 job `158403501756` **in_progress** at `Run multilingual OCR fixtures on Android 14`. The earlier #1041 Android job `158400829314` was cancelled when the code fix was pushed; do not use it as final evidence.
- Current PR candidate contains five changed paths: TESTING.md; test AndroidManifest; Java fake SAF provider; Kotlin SAF instrumentation; and the narrowly scoped production SAF cancellation fix. No other production modules changed. Compare against integration currently shows 5 commits ahead / 1 behind; the sole behind commit is this integration-branch status checkpoint, not code. Confirm PR mergeability after both checks pass.
- Exact next action: poll run #1042 job `158403501756`. On pass inspect its JUnit report and verify the cancellation test now passes (34 tests, 0 failures, 0 skipped expected); on failure inspect terminal artifact/log and patch only the evidenced cause. Then open the SAF PR, wait for both PR checks, squash-merge using exact head SHA, and verify post-merge CI. Do not mark the roadmap item complete before post-merge success. The current run's APK job is skipped; milestone APK build and download/checksum verification remain outstanding.


## SAF folder-provider coverage merged — 2026-12-23

- PR #75, [Add SAF folder provider instrumentation and cancellation fix](https://github.com/kage049754/Webtoon-Translator/pull/75), was squash-merged into `improve/irisora-overlay-polish` as `365fcafccb1d88ff49cfe7effe4d13091f7ab93f`.
- The merge contains the four test/documentation files plus the narrowly scoped production SAF cancellation exception translation in `LocalFolderSessionImporter.kt`.
- PR validation run #1043 / ID `51280565333`: fast validation and Android 14 instrumentation both **success**; milestone APK job skipped by PR-event policy.
- Downloaded and checked PR Android report artifact `irisora-android-test-results`, ID `17640536943`, ZIP SHA-256 `60a9e0570c29c11b08f984617199c9618001d36454c72d4d3c44dd355760158e`. ZIP integrity passed. JUnit report: **34 tests, 0 failures, 0 errors, 0 skipped**. All six SAF provider tests passed, including actual `CancellationSignal` propagation and coroutine cancellation.
- The earlier failing case was reproduced (33/34 pass) and fixed by re-checking the coroutine job after Android's Binder-delivered `OperationCanceledException`. The same test passed in push run #1042 and PR run #1043.
- The squash merge commit included `[skip ci]` text in its body inherited from test commits, so GitHub did not create a post-merge push workflow for the merge SHA. A fresh workflow run is deliberately triggered by this checkpoint commit, which contains `[build-apk]` in its subject; it validates the merged integration head, builds the milestone APK, and uploads the artifact.
- Physical third-party DocumentsUI, OEM providers, removable media, cloud-backed folders, and physical-device UX remain unverified.
- Next validation: poll the workflow on this checkpoint commit. Require fast JVM/zero-retention checks, Android 14 instrumentation, APK assembly, checksum verification, and uploaded APK artifact before marking the SAF roadmap item complete or sharing an APK.



## Post-merge validation and verified APK — 2026-12-23

- Integration branch head after PR #75 is merge commit `365fcafccb1d88ff49cfe7effe4d13091f7ab93f`; checkpoint/build trigger commit is `dd5b117faf42c7b3a58d1a9ef79c28c8e2c1642d`.
- Post-merge workflow #1044 / ID `51284214795` on the integration branch: **success**. Fast validation job `158419051717` passed (retry-helper tests, JVM unit tests, zero-retention guard); Android 14 job `158420116014` passed; milestone APK job `158422519340` passed.
- Post-merge Android artifact `irisora-android-test-results`, ID `17642327559`, ZIP SHA-256 `8a8c06e6bd56ed4bd7afba1457ad46f63cb9fa81732c0317a0e68b20b0dfa9e2`; downloaded ZIP integrity passed. JUnit: **34 tests, 0 failures, 0 errors, 0 skipped**; all six `LocalFolderSessionImporterAndroidTest` cases passed.
- APK artifact `irisora-debug-apk`, ID `17642506154`; artifact ZIP SHA-256 `42ac67c5820eb39ab06b1f76ae79bf13ea736772f29bfb6af2d80f5cf1edfa7f`. Downloaded ZIP integrity passed; it contains `app-debug.apk`.
- APK size: **124,215,619 bytes**. APK SHA-256: `011f4e505059fa796fc2154332dbdbefaf6e6ebafefcb58f52ca2f0eda919b6a`. APK ZIP/archive integrity passed independently; the workflow log independently recorded the same APK SHA-256 before upload.
- Verified local artifact path in this execution: `/mnt/data/IRISORA-debug.apk`. Physical-device install/smoke tests remain outstanding.
- Next implementation priority: Android instrumentation for `ImageSessionImporter` ownership transfer, cancellation at the dispatcher return boundary, EXIF fallback, and bitmap recycling; then archive-import cancellation before/after decode and proof that encoded byte arrays are cleared on success, failure, and cancellation. Preserve zero-retention behavior throughout.



## Image-session importer ownership coverage merged — 2026-12-23

- PR #76, [Add Android coverage for image-session bitmap ownership](https://github.com/kage049754/Webtoon-Translator/pull/76), was squash-merged into `improve/irisora-overlay-polish` as `7a54398cf73d248acdb48869692f05705740f0f5`.
- Source branch: `test/irisora-image-importer-ownership`; final source head `f9dcade68bcf106d7379a7c178c2f075fd1ec395`.
- Push run #1050 / ID `51324170265`: fast validation and Android 14 instrumentation both **success**. Android report artifact `17659042464`; JUnit: 39 tests, 0 failures, 0 errors, 0 skipped.
- PR run #1051 / ID `51325572243`: fast validation and Android 14 instrumentation both **success**. Android report artifact `17658599466`, downloaded and ZIP-integrity checked; JUnit: 39 tests, 0 failures, 0 errors, 0 skipped. All five `ImageSessionImporterAndroidTest` cases passed.
- Added in-memory provider-backed PNG fixtures and tests for ownership callback identity, cancellation after registration before dispatcher delivery, normal EXIF fallback, non-image MIME rejection, and bitmap recycling when owner registration throws. Provider fixture bytes are zeroed on teardown and writer completion.
- No production source code changed in this PR. The importer contract is now exercised on Android 14; physical picker and OEM-specific provider behavior remain unverified.
- The milestone APK job was skipped in push and PR validation by workflow policy. A post-merge [build-apk] checkpoint commit is being created to validate the merged integration branch and produce a fresh APK.
- Next roadmap item: add archive importer instrumentation for cancellation before/after decode and prove encoded page byte arrays are cleared on success, failure, and cancellation. Preserve the one-page in-memory limit and zero-retention contract.


## APK size reduction — active implementation checkpoint (2026-12-24)

- User requested reducing the 119 MB raw APK by cleaning duplicates/unimportant content.
- Inspected the actual uploaded universal APK from artifact 17660079271; extracted APK size is 124,215,619 bytes (118.46 MiB). APK inspection found four native ABI folders: arm64-v8a, armeabi-v7a, x86, and x86_64.
- Largest payloads are ML Kit libtranslate_jni.so (about 59.7 MiB across all four ABIs) and libmlkit_google_ocr_pipeline.so (about 39.1 MiB across all four ABIs). The two x86 ABI sets alone account for about 57.7 MiB. These are architecture-specific copies of required native code, not trash. Removing x86/x86_64 from a phone-specific artifact is safe for arm64 phones while retaining universal debug for emulator instrumentation.
- Current integration base: improve/irisora-overlay-polish at 6ad93a0291f25ac9f704f24b27254feed7682c8a.
- Working branch: perf/irisora-smaller-phone-apk.
- Implementation: add R8 code shrinking and resource shrinking to release-derived build settings; add a non-debuggable phone variant signed with the CI debug key and restricted to arm64-v8a; keep universal debug for x86_64 emulator tests; change milestone workflow to publish irisora-phone-arm64-apk and assert its ABI contents.
- Pending: commit/push, fast validation, Android 14 instrumentation, optimized APK build, artifact download, APK integrity inspection, byte-size comparison, checksum, and physical-device installation/translation checks.
- Do not delete OCR language dependencies/models or arbitrary source files: the APK inventory did not identify duplicate source payloads; the major size issue is four-ABI native library packaging and unshrunk code.


### APK size optimization — pre-build checkpoint
- Size audit and implementation are committed in this branch: `cd57fdb` (phone build variant), `91a470c` (workflow artifact), `a15af6c` (roadmap), `8b94f7c` (status).
- Branch is 4 commits ahead of `improve/irisora-overlay-polish`, 0 behind; base SHA `6ad93a0291f25ac9f704f24b27254feed7682c8a`.
- The next checkpoint commit message includes `[build-apk]` so the workflow runs fast validation, Android 14 instrumentation, and the optimized APK assembly.
- Acceptance: `assemblePhone` must pass; APK must be non-empty, contain `lib/arm64-v8a/`, contain no `armeabi-v7a`, `x86`, or `x86_64` native directories, and be uploaded as `irisora-phone-arm64-apk`. Record actual size and SHA-256 from the job log, download and inspect the artifact, and compare against the 124,215,619-byte universal baseline.
- If R8 removes required classes/resources or Gradle DSL fails, inspect the exact build logs, add only evidence-backed keep rules/fixes, and rebuild. Do not remove ML Kit OCR models or language dependencies.
- Physical-device install and translation smoke test are unavailable in this workflow and remain explicitly unverified until a real arm64 phone is tested.


## APK size optimization — build and artifact verified (2026-12-24)

- Working branch: `perf/irisora-smaller-phone-apk`; source build commit `6af99788445aeef1d22923c5e82a3b1f827dc7de`.
- Workflow #1067 / run ID `51380980657`: terminal **success**. Fast validation job `158750408239` passed (retry-helper tests, JVM unit tests, zero-retention guard). Android 14 instrumentation job `158751679994` passed. Milestone APK job `158755180469` passed: universal debug assembly, optimized phone assembly, ABI assertions, checksum, and upload.
- Optimized artifact: `irisora-phone-arm64-apk`, artifact ID `17684550409`, downloaded from GitHub Actions and verified locally at `/mnt/data/irisora-phone-arm64-apk.zip`.
- Extracted APK: 34,798,504 bytes (33.19 MiB), versus the universal baseline 124,215,619 bytes (118.46 MiB). Reduction: 89,417,115 bytes (85.28 MiB), 71.99%.
- APK SHA-256: `3a48cf6d74beebd8593a074d8d60c26705d32ef9fd57e077a9497ce3258388c0`.
- Artifact ZIP SHA-256: `3465dfbeb386a2de833a7b578e2dfc9ee5552e3462cd6a2adb5e576d141dc50a`.
- Local verification: artifact ZIP passed `unzip -t`; extracted APK passed `unzip -t`; packaged native ABI inventory is exactly `arm64-v8a`; APK contains 473 entries. Workflow independently checked for and rejected x86/x86_64/armeabi-v7a libraries.
- The size reduction comes from excluding emulator/legacy CPU-native library copies and R8/resource shrinking, not from removing OCR language support. Do not remove ML Kit assets or language dependencies.
- Physical arm64 phone installation, update-signature behavior, OCR quality, online/offline translation, overlay and Studio smoke tests remain outstanding. This artifact uses the CI debug signing key and is not a Play Store release.
- Next action: open PR to `improve/irisora-overlay-polish`, wait for PR fast and Android 14 checks, fix any evidence-backed failures, then merge only after checks pass. After merge, rebuild the phone APK on the integration branch and re-verify size/checksum before making it the default downloadable artifact.


## APK size optimization — merged and post-merge verification checkpoint (2026-12-24)

- PR #77 was squash-merged into `improve/irisora-overlay-polish` as `cd9da47971bd83165924d5b1526c7721a9d497cf`.
- PR validation on head `f4cab994d1a6ca2b11729c57551587dce38972df`: fast validation passed and Android 14 instrumentation passed; PR-event APK job was skipped by workflow policy.
- The pre-merge milestone run #1067 / ID `51380980657` built and uploaded the optimized arm64 APK successfully; artifact ID `17684550409`; size 34,798,504 bytes; SHA-256 `3a48cf6d74beebd8593a074d8d60c26705d32ef9fd57e077a9497ce3258388c0`.
- A post-merge milestone build is now being triggered from the integration branch by this checkpoint commit. Require fast validation, Android 14 instrumentation, optimized APK build, ABI assertions, artifact upload, and downloaded ZIP/APK integrity before considering the integration artifact verified.
- Physical-device install, update-signature continuity, OCR/translation smoke tests, overlay, and Studio remain outstanding. The phone variant is CI debug-signed, not a production release signature.


### Post-merge optimized APK verified — 2026-12-24
- Integration branch post-merge checkpoint commit: `fb2a55ac05d96b56e6bac6bfd2fda4c10e5fdef3`.
- Workflow #1072 / ID `51384977793`: terminal **success**. Fast validation job `158764312092` passed; Android 14 instrumentation job `158765192704` passed; milestone APK job `158768408759` passed, including optimized build, arm64-only ABI assertion, SHA-256, and artifact upload.
- Post-merge artifact `irisora-phone-arm64-apk`, ID `17685677486`; downloaded and inspected. ZIP integrity passed; APK integrity passed; native ABI inventory exactly `arm64-v8a`.
- Post-merge APK size 34,798,504 bytes (33.19 MiB), compared with baseline 124,215,619 bytes (118.46 MiB): 71.99% smaller.
- Post-merge APK SHA-256: `8d975487e99a442cc8f1b0708d16146a5ab43d64705690b897648b82aefac2a7`.
- Post-merge artifact ZIP SHA-256: `0b30f1f686f1fc38b45439fffe9118b3aaff79961ad27a62213b25e189313a60`.
- Verified downloadable file in current runtime: `/mnt/data/IRISORA-phone-arm64.apk`.
- Remaining: physical-device install and real translation/overlay/Studio smoke tests; production signing configuration and upgrade continuity. The current phone APK is CI debug-signed and ARM64-only.


## Release signing implementation — active checkpoint (2026-12-24)

- Integration base: `improve/irisora-overlay-polish` at `9653fa46123022a066c5342b1b5d208db5544480`; default branch `main` is divergent and remains a separate integration task (the current integration branch is 254 commits ahead and 2 commits behind main).
- Working branch: `release/irisora-signed-arm64`.
- This batch adds a secret-backed signing configuration to the Android `release` build type, a Gradle task that blocks release packaging unless the keystore file and all credentials are available, and ARM64-only native packaging for production release APKs. The existing `phone` test variant remains debug-signed, while `debug` remains universal for emulator CI.
- Adds `.github/workflows/release.yml`, triggered manually or by a `v*` tag. It checks that all signing secrets exist, rejects partial configuration, materializes the keystore only in the runner temp directory, verifies the APK with `apksigner`, asserts the only packaged ABI is `arm64-v8a`, records SHA-256, uploads `irisora-release-arm64-apk`, and removes the temporary keystore.
- Adds `RELEASE.md` with key-generation, secret setup, tagging, update-signature, and physical-device release-gate instructions.
- No keystore, passwords, private comic content, or generated APKs are added to Git.
- The code-side implementation is not yet end-to-end verified. Next actions: run branch fast validation, inspect results/logs, open a PR to `improve/irisora-overlay-polish`, wait for PR checks, merge only after success, and verify post-merge fast validation. A signed release artifact cannot be produced until the repository owner configures all four documented GitHub Actions secrets.
- Physical-device installation and overlay/OCR/translation/Studio/privacy/accessibility smoke tests remain blocked on access to a real ARM64 Android phone; no device result is claimed.


### Release signing PR validation and reproducible build smoke test — 2026-12-24

- Release-signing source commit: `741ec68f61d370ea96c76942b96d50d9dcc63b80`; PR #78 from `release/irisora-signed-arm64` to `improve/irisora-overlay-polish`.
- Push workflow #1078 / run ID `51403016331`: **success**. Fast validation job `158827199092` passed; Android 14 multilingual OCR job `158828261415` passed (39 tests, 0 failures, 0 skips). The milestone APK job was skipped because this commit did not request an APK build.
- PR workflow #1079 / run ID `51403615697`: **success**. Fast validation job `158829167678` passed; Android 14 multilingual OCR job `158830338211` passed; no failed checks.
- PR #78 is open and mergeable at the last check; it has not been merged. Its current base is the integration branch head `9653fa46123022a066c5342b1b5d208db5544480`.
- Added milestone-only release-build verification to `.github/workflows/build.yml`: create a disposable JKS key in runner temp, export its path/credentials only through the job environment, run `verifyReleaseSigning assembleRelease`, verify APK signature with `apksigner`, assert ARM64-only native contents, record a SHA-256, and delete the temporary key. The disposable test-signed APK is not uploaded or treated as a distributable release.
- Corrected macOS Base64 newline command and documented that GitHub's manual workflow-dispatch option is unavailable until `.github/workflows/release.yml` is present on the repository default branch; a version-tag push remains the available trigger on a non-default integration branch.
- Next: the commit containing these workflow/doc changes uses `[build-apk]`; wait for terminal fast validation, Android 14 tests, debug/phone assembly, disposable-key release assembly/signature/ABI checks, and phone artifact upload. Then wait for PR #78 checks on the updated head and merge only when both are successful.
- A production-signed APK still requires the repository owner to add all four `IRISORA_RELEASE_*` Actions secrets. Physical-phone smoke tests and production update-signature continuity remain release gates.


## Release-signing workflow merged and validated — 2026-12-24

- PR #78, `Add secret-backed signed ARM64 release workflow`, was squash-merged into `improve/irisora-overlay-polish` as `a2b50fee2c3513d814605e6c4471d8f88d955740`.
- Source head: `913d0a81f4e3e29ec5565c5b9a4a7c327308d530`. The post-merge integration branch points at the merge commit.
- Push workflow #1083 / ID `51405126106`: terminal **success**. Fast validation and zero-retention guard passed; Android 14 instrumentation passed; milestone build passed for universal debug, optimized ARM64 phone variant, and a release APK signed with a disposable CI-only JKS key. The temporary key was deleted after signature verification.
- PR workflow #1084 / ID `51405136133`: terminal **success**. Fast validation and Android 14 instrumentation passed.
- Disposable signed release APK certificate SHA-256: `791b3abfea8722226b7082ac92f50b5ffe7a5d13d59dfa35bae04793185b8571`. This is a CI-only throwaway certificate, not a production signing identity.
- Optimized phone artifact: `irisora-phone-arm64-apk`, artifact ID `17694936005`, downloaded and inspected. APK size `34,798,504` bytes (`33.19 MiB`); ABI inventory exactly `arm64-v8a`; APK and artifact ZIP integrity checks passed. APK SHA-256: `09ea47a0ad5fed5d52cd2d0ed165f812c121d31b3914fedff1748eaa7c160c3d`.
- Local verified artifact: `/mnt/data/IRISORA-phone-arm64-run1083.apk`. This `phone` variant remains CI debug-signed and is not the production release artifact.
- The milestone CI disposable-key smoke-build roadmap item is complete. A production-signed APK still requires the owner to create and securely back up the permanent keystore, configure all four documented Actions secrets, and build with the same certificate intended for future updates.
- Newly identified hard release blocker: app configuration remains `compileSdk=34`, `targetSdk=34`, and AGP `8.5.2`. Google Play's policy effective August 31, 2026 requires API 36 for new apps and updates. Android's API 36 toolchain requires at least AGP 8.9.1; the current CI Gradle 8.7 is below the AGP 8.9.x compatible Gradle 8.11.1 floor. API 36 migration (toolchain, edge-to-edge, predictive back, adaptive layouts, and MediaProjection lifecycle) is now a top-priority release gate.
- Archive cleanup branch: `test/irisora-archive-byte-cleanup`, head `d1191016de7d16ddaf39f195f72c2281a7838b8f`. Unit tests passed in the restarted run #1082, job `158874085740`; Android 14 instrumentation job `158874083132` remains **in_progress** at the last status check. Do not merge or mark archive instrumentation complete before terminal success and report inspection.
- Physical-device installation, real OCR/translation, MediaProjection runtime behavior, TalkBack, zero-retention process-death checks, and production signature update continuity remain outstanding.


## ARISE checkpoint — Android 16 / API 36 migration (2026-12-24)

- Integration branch/head at implementation start: `improve/irisora-overlay-polish` / `39105e731fa4657a81ddd80af9dea719d7deb083`.
- Active implementation branch: `platform/irisora-android16-api36`, created from the integration head above.
- Migration batch: AGP 8.9.1; Kotlin/Compose compiler 2.2.21; Gradle 8.11.1 in build and release workflows; compileSdk/targetSdk 36; Android 16 emulator instrumentation; edge-to-edge setup, safe-drawing/IME insets, and app-theme-aware system-bar icon contrast.
- Concurrent archive byte-cleanup run #1082 / ID `51404620545`, attempt 2, head `d1191016de7d16ddaf39f195f72c2281a7838b8f`: fast validation job `158874085740` **success**; Android 14 emulator job `158874083132` **in_progress** at last observation. Do not merge the archive branch until the emulator result and report are reviewed.
- Integration docs-checkpoint run #1086 / ID `51417094937`, head `39105e731fa4657a81ddd80af9dea719d7deb083`: fast validation job `158875882869` **success**; Android 14 emulator job `158876789480` **in_progress** at last observation.
- Production signing remains unconfigured: the stable production keystore secrets are not present. A disposable-key CI release smoke test is not a distributable release signature.
- Physical-device runtime testing, including the user's Android 13 phone, remains outstanding. Android 16 emulator results will not substitute for physical-device validation.
- Resume: poll run #1082 job `158874083132` and run #1086 job `158876789480`; review terminal logs and instrumentation XML; then validate this Android 16 branch. Repair failures from logs, rebuild, and update this checkpoint with exact commit/run/job/artifact evidence.


## Android 16 migration merged — 2026-12-24

- PR #79, [Migrate IRISORA to Android 16 and edge-to-edge](https://github.com/kage049754/Webtoon-Translator/pull/79), was squash-merged into improve/irisora-overlay-polish as e56fd8cd904f2724545e515d8a07c1423a6ad204 (source head 0447dce4828e4a2e9614e296a5be15ec18ec316e).
- PR workflow #1089 / ID 51418667733: fast validation job 158881243668 success; Android 16 emulator instrumentation job 158883239158 success; milestone APK skipped by PR policy.
- Source-branch push workflow #1088 / ID 51418629638: fast validation job 158881255750 success; Android 16 emulator instrumentation job 158882872031 success; milestone APK job 158886588851 success, including debug/optimized phone assembly and disposable-key release signing smoke test. Artifact irisora-phone-arm64-apk, ID 17700188593, was uploaded (ZIP size 17,886,061 bytes). Artifact download and APK checksum inspection have not yet been completed in this run; do not describe it as verified.
- PR #73 was closed as superseded by PR #75, which already merged provider-backed SAF truncation/cancellation tests. No branch or commits were deleted.
- Integration branch HEAD after documentation checkpoints: e973a8528d947380200d002748f1b357f29c7892. Post-merge workflow #1090 / ID 51470320014 was cancelled by workflow concurrency while fast validation was still running (job 159057556810); no test failure was reported. Docs commit run #1091 / ID 51470465070 was also cancelled by concurrency. Latest docs-head workflow #1092 / ID 51470470727 is queued with no jobs created at last poll. Poll #1092; do not mark it passed until terminal. Current documentation checkpoint commit 8c6cecc517ffbad2ba68d5bebd93c366b7572106 uses [skip ci] to avoid another redundant workflow.
- Android 16 toolchain (AGP 8.9.1, Kotlin/Compose 2.2.21, Gradle 8.11.1), compileSdk/targetSdk 36, Android 16 emulator CI, and the first MainActivity edge-to-edge/inset pass are merged. Dialogs/secondary surfaces, predictive-back interaction tests, tablet/window resizing, and MediaProjection lifecycle validation remain open.
- Lifecycle inspection: OverlayService.onDestroy() cancels service work, removes selector/overlay/button views, releases capture resources, closes each OCR/translation client independently, and clears per-session online consent. Projection system-stop callback cancels child work before capture/UI teardown. ScreenCaptureManager serializes reader acquisition/retirement, closes acquired Images before releasing reader leases, unregisters display listeners, releases the VirtualDisplay, and retires ImageReaders.
- No new MediaProjection defect was confirmed by source inspection alone. Next bounded task is an evidence-backed lifecycle test/audit of service startup failure, system onStop, repeated stop, and reader retirement/cancellation races. Do not mark physical-device behavior verified from emulator results.
- Public platform references reviewed: MediaProjection.Callback onStop resource-release contract (https://developer.android.com/reference/android/media/projection/MediaProjection.Callback) and foreground-service requirements (https://developer.android.com/develop/background-work/services/fgs); predictive-back Compose guidance (https://developer.android.com/develop/ui/compose/system/predictive-back-setup).
- Physical Android 13–16 device behavior, screen-lock stop, notification/system stop affordance, real OEM capture resizing, TalkBack, actual online-consent provider use, and zero-retention after process death remain physical/runtime gates. Production signing secrets are still owner-configured and unavailable to this run.


## ARISE checkpoint — MediaProjection reader lease regression batch (2026-12-24)

- Integration branch: `improve/irisora-overlay-polish`, current base HEAD `d2ba172b48b0f719d9753cce8658e34da6cfe29e`. The two commits after workflow #1092's tested SHA `e973a8528d947380200d002748f1b357f29c7892` are documentation-only status corrections; compare reports 2 commits ahead, 0 behind, with only IMPLEMENTATION_STATUS.md changed.
- Latest verified integration workflow: #1092 / ID `51470470727`, head `e973a8528d947380200d002748f1b357f29c7892`, terminal success. Fast validation job `159058183453` passed (unit tests and zero-retention guard); Android 16 emulator job `159059535818` passed; milestone APK job `159063019731` skipped by policy. Android test report artifact `17722155534`, digest `sha256:8c150e2e00b9c99bb9c95b5bf51e8b4c6b5a79481ef7e2e2d2fdd48f94c26fde`.
- Android 16 phone candidate from source-branch workflow #1088 / ID `51418629638`, artifact `17700188593`, downloaded and inspected. ZIP size 17,886,061 bytes; ZIP SHA-256 `5b8fb93ca9a9b042e9c0d9fc4ddd50bd69a08ea0b6140fdb6014cf6f157d850d`; contained APK size 34,768,575 bytes; APK SHA-256 `e3b504f01159a0199dd8bf58438629624758c15a35927506375b28f5bf3c10cb`. ZIP and APK integrity passed; packaged native ABI is exactly arm64-v8a. Candidate is CI debug-signed, not a production release.
- Lifecycle source review: OverlayService rejects duplicate active starts; registers MediaProjection.Callback before starting the capture pipeline; system `onStop` cancels child scan/provider work before capture/UI teardown; app teardown unregisters callback and stops projection; `onDestroy` repeats cleanup idempotently and closes each SDK independently. ScreenCaptureManager serializes reader selection/acquisition against retirement, closes acquired Image before releasing its reader lease, and retires old readers after surface replacement.
- New bounded regression batch: branch `test/irisora-projection-lease-races`, test commit `bb31c27c2f1e447d8a038212f2923224505951c7`, PR #80 (`https://github.com/kage049754/Webtoon-Translator/pull/80`). Added a 100-iteration concurrent retire/final-release race test and a cancellation-during-lease test proving deferred close occurs exactly once.
- CI for the initial test head: push run #1094 / ID `51586497873`, fast validation job `159441118723`; PR run #1095 / ID `51586514425`, fast validation job `159441150966`. Both were in progress at the last observation; the documentation checkpoint commit now advances the PR head, so verify the newest runs for the updated head and do not infer these older runs passed.
- Next action: poll the latest push and PR workflow runs for the current PR head; inspect test logs/report if failed; fix and rerun. Merge PR #80 only after the latest head checks pass. After merge, update this status with the merge SHA and post-merge run evidence.
- Physical-device gates remain: Android 13–16 projection start/stop, notification/system stop chip, lock/unlock, rotation/captured-window resize, repeated sessions, OCR/translation overlay, TalkBack, and zero-retention after process death. Android emulator evidence does not substitute for these checks. Production signing secrets remain owner-configured and unavailable to this run.


### CI wait checkpoint — PR #80 / Android 16 emulator (2026-12-24)

- Current PR branch: `test/irisora-projection-lease-races`; last documentation commit before this checkpoint: `88ff6461974d0d42ca5a9e358ac17e2c7cf54aa8`. PR #80 remains open against integration branch base `d2ba172b48b0f719d9753cce8658e34da6cfe29e`.
- Latest push workflow #1096 / ID `51586704001`, head `88ff6461974d0d42ca5a9e358ac17e2c7cf54aa8`: fast validation job `159441919173` **success**; Android 16 emulator job `159443309368` **in_progress** at last poll, running multilingual OCR fixtures. No milestone APK requested.
- Latest PR workflow #1097 / ID `51586711562`, same head: fast validation job `159441949372` **success** (unit tests and zero-retention guard); Android 16 emulator job `159443073226` **in_progress** at last poll, running multilingual OCR fixtures. No artifact uploaded yet.
- Earlier push/PR workflows #1094 / ID `51586497873` and #1095 / ID `51586514425` were cancelled by workflow concurrency after the branch advanced; they are superseded, not test failures.
- Exact resume action: poll #1097 job `159443073226` and #1096 job `159443309368` to terminal state. If Android 16 instrumentation fails, download job logs and the test-report artifact (if uploaded), identify the failing fixture/step, repair, commit, and rerun. If PR checks pass, recheck PR #80 head/base and mergeability, then merge; afterwards poll post-merge integration validation and update this file with the merge SHA and run evidence.
- Do not infer Android 16 emulator completion from the passed fast-validation jobs. Physical-device MediaProjection, OEM rotation/lock/system-stop, TalkBack, and process-death zero-retention tests remain unverified.


## ARISE checkpoint — gradient-aware bubble reconstruction (2026-12-24)

- Integration branch: `improve/irisora-overlay-polish`.
- Current branch head: `a7a7bd4a05005df3173151c6bbce35b442c85673`.
- Implementation commits since previous integration head `7f2091e27783dcaf78a26ed3dcbc60ff8e5c1b42`:
  - `7095edc7480fbaab782d1e77d3535081e4e789d9` — add pure axis-aligned RGB gradient fitting and overlay shader support.
  - `e6d8ca27fe3cd24747df286e81e31a65be40f338` — pass gradient estimates through the floating overlay construction paths and add regression tests.
  - `a7a7bd4a05005df3173151c6bbce35b442c85673` — render reconstructed gradients in the Image Translation Studio preview.
- Changed files: `BackgroundPatchPolicy.kt`, `TranslationOverlayView.kt`, `OverlayService.kt`, `ImageTranslationStudioDialog.kt`, and `BackgroundPatchPolicyTest.kt`.
- Design: sample 20 perimeter pixels around each OCR region; fit both horizontal and vertical linear RGB gradients; choose the lower-residual fit; use confidence thresholds to reduce or suppress the patch on irregular/textured artwork. No page pixels, samples, or gradient data are persisted; all remain in the active scan/studio session.
- Targeted tests added: uniform bubble fill, vertical gradient, horizontal gradient, textured-artwork fallback, uncertain gradient, and empty sample behavior. These tests have not yet been confirmed by CI.
- CI: workflow #1113 / ID `51612286689`, head `a7a7bd4a05005df3173151c6bbce35b442c85673`, was queued at last observation. Runs #1110 / `51611339189`, #1111 / `51612087699`, and #1112 / `51612159424` were cancelled by newer pushes before complete validation; none counts as a pass. Exact next action: poll #1113 until terminal, inspect unit-test and zero-retention results, then Android 16 instrumentation. Fix any failure from logs and rerun.
- APK: not yet built for this batch. The next checkpoint commit will request a milestone APK via `[build-apk]`; only report an APK after downloading/inspecting the artifact and recording its checksum.
- Remaining restoration gap: this is axis-aligned linear gradient reconstruction, not texture-aware inpainting. Complex manga screentones, gradients with non-linear shading, patterned bubbles, outlines, and artwork behind lettering require additional work and real-device visual validation.
- Physical-device verification remains outstanding; Android emulator evidence is not a substitute. Production signing secrets remain owner-configured and unavailable.


## ARISE wait checkpoint — gradient batch and long-dialogue fit (2026-12-24)

### Integration branch: gradient-aware bubble reconstruction
- Branch: `improve/irisora-overlay-polish`; documentation checkpoint head before this entry: `9f21112db86b7c8c4897883494b4716227c7d6d0`.
- Gradient implementation commits: `7095edc7480fbaab782d1e77d3535081e4e789d9`, `e6d8ca27fe3cd24747df286e81e31a65be40f338`, `a7a7bd4a05005df3173151c6bbce35b442c85673`.
- Milestone workflow #1114 / ID `51612434739`, head `9f21112db86b7c8c4897883494b4716227c7d6d0`: fast validation job `159527936817` **success**; Android 16 emulator job `159529067765` **in_progress** at last observation; APK job has not started; no artifact yet. The prior workflow #1113 / ID `51612286689` was cancelled by the next push and is not a pass.
- Exact next action: poll #1114 job `159529067765` to terminal; inspect Android test report and logs. Then inspect the milestone APK job, download the artifact, verify APK/ZIP integrity, inspect ABI contents, and record SHA-256 before claiming an APK.
- This batch fits smooth axis-aligned RGB gradients in the floating overlay and studio preview; full texture-aware inpainting and physical-device artwork preservation remain unimplemented/unverified.

### Separate PR: long dialogue fitting in studio
- Branch: `feature/irisora-studio-text-fit`; head `6dbe939f5120c70ff30ac2e8eb54057e584c7f81`.
- PR #82: https://github.com/kage049754/Webtoon-Translator/pull/82, base `improve/irisora-overlay-polish` at `9f21112db86b7c8c4897883494b4716227c7d6d0`.
- Push workflow #1116 / ID `51612870594`: fast validation job `159529382179` **in_progress** at last observation.
- PR workflow #1117 / ID `51612959289`: fast validation job `159529525914` **in_progress** at last observation.
- Do not merge until both latest-head workflows pass. If either fails, retrieve logs, repair, and rerun. The branch is one commit ahead of its base and changes only the studio preview/layout policy/tests.
- No APK or physical-device evidence is claimed for PR #82.


## ARISE checkpoint — PR #82 merged; artwork-safe bounds verification active (2026-12-24)

- Integration branch: `improve/irisora-overlay-polish`.
- Current integration HEAD: `d29336ee8c9e122240444d845ebbd2b9900193a8` (squash merge of PR #82).
- PR #82, long translated dialogue fitting, merged as `d29336ee8c9e122240444d845ebbd2b9900193a8`. Push run #1116 / ID `51612870594` and PR run #1117 / ID `51612959289` both completed successfully: JVM unit tests, zero-retention guard, and Android 16 emulator instrumentation passed. Android test report artifact `17780296035` was downloaded; XML reports 39 tests, 0 failures, 0 errors, 0 skipped. Artifact ZIP SHA-256: `2e7ae19dbee3a7fc3886a2db426b474c46b8a536d1e61ff69465d252ddee1cd5`.
- PR #82 now removes the studio six-line truncation cap and progressively reduces font size based on Compose's actual overflow measurement, down to a 4.5sp floor. This is studio-preview behavior; floating overlay fitting was not changed in that PR.
- Integration milestone run #1114 / ID `51612434739`, head `9f21112db86b7c8c4897883494b4716227c7d6d0`: fast validation passed; Android 16 instrumentation passed. Android report artifact `17780000546` was downloaded and inspected: 39 tests, 0 failures, 0 errors, 0 skipped; artifact ZIP SHA-256 `086c9b06b6d5701eea44657b7c1b4a4ba437074ee07f5fef554abb8ae63ab9d4`. Its milestone APK job was cancelled when PR #82 advanced the integration branch; no APK was produced or verified by #1114.
- Post-merge integration workflow #1120 / ID `51614622232`, head `d29336ee8c9e122240444d845ebbd2b9900193a8`: fast validation was in progress at last observation. It was not an APK build trigger.
- PR #83, artwork-safe text expansion, is open at head `b9dea908c24e27c1b05a967825a9c381b34443af`. It limits expansion according to sampled background confidence so textured regions keep the original OCR bounds, uncertain gradients receive modest expansion, and confident bubble fills retain neighbor-safe expansion. Push run #1118 / ID `51613656504` and PR run #1119 / ID `51613701802`: fast validation passed; Android 16 instrumentation remained in progress at last observation.
- PR #83 was based on integration commit `94cc8e2d698910c19939f6382168d90159794e9a`, before PR #82 merged. It is therefore behind current integration and currently reports mergeable=false. After both #1118/#1119 reach terminal success, synchronize PR #83 by applying its four-file change set to the latest integration tree, preserve the PR branch changes, create a non-force-pushed merge commit with both parents, update the PR branch with expected-head protection, then rerun push/PR CI. Do not merge until the updated head passes.
- Exact next actions: (1) poll #1120 fast validation; (2) poll #1118/#1119 Android 16 jobs and inspect reports/logs; (3) sync PR #83 with current integration, rerun checks, merge only after success; (4) request a new milestone APK with a `[build-apk]` commit after the source batch is merged; (5) download/inspect the phone APK, verify ZIP/APK integrity, ABI inventory, size, and SHA-256. No APK from this batch is currently verified.
- Physical-device testing remains outstanding; emulator results do not establish real-device UI, OCR accuracy, line-art preservation, TalkBack, memory, or battery behavior.


## ARISE checkpoint — HTTP cleanup-order race and PR #83 synchronization (2026-12-24)

- Integration branch: `improve/irisora-overlay-polish`.
- Latest code head: `4655430406bcf6819577c882e0455605164999fe`.
- Previous post-merge workflow #1120 / ID `51614622232`, head `d29336ee8c9e122240444d845ebbd2b9900193a8`: **failure**. Fast validation ran 267 JVM tests; 1 failed: `CancellableHttpRequestTest.disconnectsConnectionAfterSuccessfulRequest` at test line 42. Logs showed the caller could observe the result before the worker's `finally` block disconnected the connection. This is a cleanup ordering race, not a dependency-rate-limit failure; the retry helper itself passed.
- Fix commit `4655430406bcf6819577c882e0455605164999fe`: disconnect the active connection before resuming success/failure/cancellation, preserving exactly-once cleanup through an AtomicReference compare-and-set. Added a failure-path test that asserts disconnect completes before IOException propagation.
- Fix verification run #1121 / ID `51615277114`, head `4655430406bcf6819577c882e0455605164999fe`: fast validation was in progress at last observation. Exact next action: inspect terminal result and logs; if failure persists, use the test report and fix/rebuild.
- PR #83 artwork-safe expansion branch was synchronized with current integration after PR #82 merged. Merge commit on PR branch: `fbe24eea87a4e2e67313f3e5eca65735223101a8`, parents are integration head `4655430406bcf6819577c882e0455605164999fe` and prior PR head `b9dea908c24e27c1b05a967825a9c381b34443af`. Compare against integration: 0 behind, 2 commits ahead, exactly four changed files. The studio hunk was manually applied onto the newer studio file, preserving PR #82's long-text overflow fix.
- PR #83 push run #1122 / ID `51615486586` and PR run #1123 / ID `51615495597`, current head `fbe24eea87a4e2e67313f3e5eca65735223101a8`: both were in progress at last observation. Earlier PR #83 head `b9dea908c24e27c1b05a967825a9c381b34443af` had push #1118 and PR #1119 terminal success; each passed JVM tests, zero-retention, and Android 16 instrumentation. The PR Android report artifact `17780028114` was downloaded and inspected: 39 tests, 0 failures, 0 errors, 0 skipped; ZIP SHA-256 `f9cc56de244fa9667a6eb8d70be299e863dba127d3dbf7d5daaf6453e60831c6`.
- Do not merge PR #83 until latest synchronized-head runs #1122/#1123 pass. Then merge and verify the post-merge integration run.
- APK: no current APK from the cancelled run #1114. The next full milestone build should be requested only after the current integration and PR work is merged and fast validation is green. No artifact/checksum is claimed for the latest code.
- Physical-device testing remains outstanding; Android 16 emulator evidence does not replace device validation.


## ARISE checkpoint — PR #80/#83 merged; Android 16 and APK evidence — 2026-12-25

- Integration branch: `improve/irisora-overlay-polish`.
- PR #80 merged as `4be4573a0222df1ff30e6745d9d43491fecec8ef` (ImageReader lease retirement/cancellation race tests). PR #83 merged as `9b24956fdd7e3089e92162fcae3bff4b4e1b1261` (confidence-aware OCR replacement bounds for textured artwork, applied to overlay and studio; long-dialogue studio fit retained).
- PR #83 synchronized-head push run #1122 / ID `51615486586` and PR run #1123 / ID `51615495597`: both terminal success. Fast validation and zero-retention guard passed; Android 16 emulator jobs `159539175936` and `159539321375` passed. These checks were on head `fbe24eea87a4e2e67313f3e5eca65735223101a8`.
- Integration fix run #1121 / ID `51615277114` on head `4655430406bcf6819577c882e0455605164999fe`: fast validation job `159537325897` success; Android 16 emulator job `159538703683` success; milestone APK job `159542368442` success. Emulator XML: 39 tests, 0 failures, 0 errors, 0 skipped. Report artifact `17779798244`, ZIP SHA-256 `e3aa946d6229017ad2970065650431bb8efda6e5e4ffe9c92b00f1de9156dd80`.
- APK artifact `17781326484` was downloaded and inspected. ZIP: 17,905,669 bytes, SHA-256 `df9949e0aedba895808a9349e6e051472b7147cc7b0c7b7e4e68e7be54e129b6`. APK: 34,801,343 bytes, SHA-256 `8c9b40efb9ebaecaa58dfed2f195ae409993252ea043eb3a94e740aa89954b83`. ZIP/APK integrity passed; native ABI inventory is exactly arm64-v8a. This artifact predates PR #83's merge and is not the final merged-code candidate.
- The PR #83 source review confirms the geometry policy uses existing in-memory background confidence; textured/low-confidence regions avoid unsafe expansion, and high-confidence fills retain neighbor-safe expansion. No new page-content persistence path is introduced. Complex screentones/nonlinear texture inpainting remains unsolved.
- Next: this documentation checkpoint requests a fresh milestone APK for the merged integration head. Wait for its workflow, inspect logs/artifact, download and verify ZIP/APK checksums and ABI. Then continue with the highest-priority unfinished Android 16 task: dialog/secondary-surface edge-to-edge and predictive-back audit, with regression tests. Physical-device Android 13–16 lifecycle/OEM/TalkBack/zero-retention tests and production signing remain external gates.


## ARISE checkpoint — Android 16 secondary-surface inset hardening (2026-12-26)

- Starting integration HEAD: `5e9bb2eb096f5518dde1be038cfee146aea2f776`, branch `improve/irisora-overlay-polish`.
- The branch-head milestone workflow #1125 / ID `51693531730` completed successfully on 2026-12-25: fast validation job `159797530615`, Android 16 multilingual OCR emulator job `159798712154`, and milestone APK job `159801078995` all passed. The Android test report artifact is `17812861513` (artifact digest `0338fad948757202f7dfd6037592b6e315c811ced3d47d772ef84f95f541d17b`).
- Phone APK artifact `17812524556` downloaded and inspected. ZIP size 17,905,688 bytes, SHA-256 `612aab1afdbc80227a7c7468da110f713ffe51c65064bca3758fc7a7d96194d2`; archive integrity passed. Contained `app-phone.apk`: 34,801,343 bytes, SHA-256 `8c9b40efb9ebaecaa58dfed2f195ae409993252ea043eb3a94e740aa89954b83`; APK integrity passed; packaged native ABI inventory is exactly `arm64-v8a`. This is the API 36 branch-head debug-signed phone build, not a production-signed release.
- Current implementation batch: apply `WindowInsets.safeDrawing` and `imePadding()` to the near-full-screen Image Translation Studio surface; apply IME padding before scrolling the settings editor; set `windowSoftInputMode="adjustResize"`; add Android instrumentation asserting the studio's fixed close action remains visible after opening the dialog. No page data, OCR text, translations, or new persistent state are introduced.
- Research basis: Android's Compose inset guidance recommends applying safe-drawing insets to prevent system UI overlap and IME padding to keep fields/actions reachable; Android 16 enforces edge-to-edge and predictive back for target API 36. References: https://developer.android.com/develop/ui/compose/system/insets and https://developer.android.com/about/versions/16/behavior-changes-16.
- Targeted source review: changes are limited to layout/inset handling, activity soft-input configuration, and one UI regression test. No permission, network, persistence, capture, or provider behavior changes.
- CI for this implementation commit: pending at checkpoint creation; record the exact new run/job IDs after push, then inspect logs and Android 16 instrumentation result before marking the roadmap subtasks complete.
- APK from this UI-only batch is not requested; the just-verified branch-head APK above is the latest milestone artifact. Rebuild at the next meaningful milestone.
- Physical-device checks remain outstanding: actual keyboard/IME behavior, notch/cutout and gesture navigation on OEM devices, Android 13–16 MediaProjection stop/rotation/lock flows, TalkBack, low-end performance, and production signing secrets.
- Exact next action: verify this commit is the branch head, inspect its fast-validation and Android 16 workflow jobs, repair any failure from logs, then continue the remaining dialog/predictive-back/adaptive-window audit.


## Verified — Android 16 secondary-surface insets (2026-12-26)

- Implementation commit: `113bdf7cfb778c5876c740e6ca04dd54096faa8b` on `improve/irisora-overlay-polish`.
- Push workflow #1126 / ID `51871262351`: terminal **success**. Fast validation job `160368765821` passed JVM unit tests and the zero-retention source guard. Android 16 emulator job `160369582083` passed; milestone APK job was correctly skipped for this UI-only commit.
- Android test report artifact `17882536064`, digest/SHA-256 `b643208e69808b5e62fa3306c46dcef3e720e01a3579fa0139a48a2f5ad56d21`; downloaded ZIP integrity passed. XML reports **40 tests, 0 failures, 0 errors, 0 skipped**. New `imageStudioKeepsItsCloseActionVisibleOnEdgeToEdgeDisplays` passed.
- Implementation: safe-drawing and IME insets on the near-full-screen Image Translation Studio surface; IME padding before settings-editor scrolling; `windowSoftInputMode="adjustResize"`; Android 16 dialog visibility regression test. No page content, OCR text, translation, or new persistent data was introduced.
- The next unfinished Android 16 item is actual system predictive-back behavior. Source search found no app-level `BackHandler`, `onBackPressed`, `OnBackInvoked`, or `KEYCODE_BACK` interception; target API 36 already defaults predictive back on. The next batch makes the opt-in explicit and exercises a real left-edge gesture on the Android 16 emulator.
- Physical-device keyboard, cutout/OEM navigation, tablet resizing, MediaProjection, TalkBack, and production-signing validation remain outstanding.


## Verified — Android 16 predictive-back gesture (2026-12-26)

- Implementation commit: `f0c9118dc1c524cab6aac3af3faba4dcfd0a6b66`.
- Push workflow #1127 / ID `51872237297`: terminal **success**. Fast validation job `160371929733` passed JVM unit tests and the zero-retention source guard. Android 16 emulator job `160372709350` passed; milestone APK job was skipped.
- Android test report artifact `17882587454`, digest/SHA-256 `788d6c8a24be73a0f35f7ec0fec98f6947ab04f6941d2e3ce93fd89c900bb123`; downloaded ZIP integrity passed. XML reports **41 tests, 0 failures, 0 errors, 0 skipped**. `systemBackGestureDismissesStudioAndReturnsToHome` passed after switching the emulator to gesture navigation and swiping from the left edge.
- Explicitly set `android:enableOnBackInvokedCallback="true"`. No legacy back interception was found in application source. This verifies studio-dialog dismissal on Android 16 emulator only; toolbar/exit and busy-session back behavior plus physical-device predictive-back animation remain open.
- Next task: adaptive large-window layout. Cap the home content column at 560dp and studio surface at 960dp, centered on wide windows; verify using a 1,200dp-wide Android 16 emulator override. No page-content persistence or provider behavior is involved.
- No APK was requested for this instrumentation-only milestone. The last verified API 36 phone APK remains artifact `17812524556` with APK SHA-256 `8c9b40efb9ebaecaa58dfed2f195ae409993252ea043eb3a94e740aa89954b83`; it predates these UI-only changes.


## ARISE checkpoint — adaptive large-window test assertion hardening (2026-12-27)

- Starting HEAD: `0df3efe5d32ffe4d5958cf3fde5b18a06b084e2f` on `improve/irisora-overlay-polish`.
- Workflow #1128 / ID `51873474607`: terminal success. Fast validation job `160375897506` passed JVM tests and zero-retention guard (62 Kotlin files, 21 reviewed settings keys). Android 16 emulator job `160376649219` passed; APK job `160378913384` skipped.
- Android report artifact `17883231515`, SHA-256 `ff9f648c6867ebfb9b6435e264bdf2bd4d555c8681215f9327b9f5e7cccbcc2e`; downloaded ZIP contains XML reporting 42 tests, 0 failures, 0 errors, 0 skipped. Adaptive large-window test ran at 1,200dp emulator width.
- Review identified that the original adaptive test measured child buttons rather than the actual capped surfaces. This batch adds test-only Compose tags to the home content container and studio Surface and measures those actual bounds, including home centering. No content or persistent state is exposed through these tags; no capture, OCR, network, or persistence behavior changes.
- Follow-up commit/CI state will be recorded after the ref update and workflow start. Physical tablet/foldable resizing, Android 13–16 MediaProjection lifecycle, TalkBack, low-end profiling, production signing, and signed release artifact remain unverified.
- Next: verify the new branch-head fast and Android 16 emulator workflows; then continue predictive-back explicit-close and busy-session behavior coverage.


## ARISE wait checkpoint — adaptive container assertion batch (2026-12-27)

- Implementation commit: `6d3d6960a6db75cfb0d2273b40bf45b252050612`; branch: `improve/irisora-overlay-polish`.
- Changes: add test-only tags to the actual 560dp home container and 960dp studio Surface; update Android instrumentation to assert those surfaces' measured bounds and home centering instead of inferring layout width from child buttons.
- Review: source changes are limited to Compose test tags/imports and the adaptive instrumentation assertion. The tags identify layout containers only; no page content or sensitive state is exposed. No persistence, provider, OCR, capture, or resource-lifecycle code changed.
- Previous base evidence remains run #1128 / ID `51873474607`: fast validation and Android 16 emulator passed; 42 tests, 0 failures/errors/skips; artifact `17883231515`, SHA-256 `ff9f648c6867ebfb9b6435e264bdf2bd4d555c8681215f9327b9f5e7cccbcc2e`.
- Verification state for this new commit: branch ref update succeeded, but GitHub currently returns no push workflow for commit `6d3d6960a6db75cfb0d2273b40bf45b252050612` (checked both branch workflow list and commit-associated push runs). No test result is claimed for this commit. The available GitHub connector exposes workflow reads and reruns, but no workflow-dispatch action; exact next action is to obtain a real validation run through a supported push/PR workflow trigger, then inspect fast and Android 16 jobs/logs before marking this test correction verified.
- Next engineering item remains toolbar/explicit-close and busy-session predictive-back coverage; inspect current implementation first and avoid inventing a busy state. Physical-device adaptive behavior, MediaProjection Android 13–16, TalkBack, performance, production signing, and release APK remain outstanding.


## Exact CI wait state — adaptive container assertion batch (2026-12-27)

- Current validation workflow: #1130 / ID `52029991381`, URL https://github.com/kage049754/Webtoon-Translator/actions/runs/52029991381.
- Workflow head: `8e6028113768ec102339c294773cce1ada2dd1fc` (documentation checkpoint commit containing the implementation at `6d3d6960a6db75cfb0d2273b40bf45b252050612`).
- Fast-validation job: `160873897630`, state **queued** at 2026-12-27 00:13:55Z. No terminal result or artifact yet. The earlier run #1129 / ID `52029963448` for the code-only commit was cancelled when the documentation checkpoint push superseded it; it is not a test failure.
- Exact resume action: poll run #1130/job `160873897630`; inspect its logs and terminal result. If Android instrumentation is scheduled as a dependent job, poll that too and inspect the report. Repair any failure and rerun. Do not mark the adaptive assertion correction verified until these checks pass.


## ARISE repair checkpoint — adaptive large-window testTag compilation (2026-12-27)

- Active branch: `improve/irisora-overlay-polish`; pre-repair HEAD: `b6fdb74c85cabe3fc485795309025a399905ca83`.
- Previous verified base: workflow #1128 / ID `51873474607`; fast validation and Android 16 emulator passed, with 42 tests and no failures. The measured-container assertion correction is the current unverified batch.
- Latest validation attempt: workflow #1130 / ID `52029991381`, head `8e6028113768ec102339c294773cce1ada2dd1fc`, terminal **failure**. Fast-validation job `160873897630` failed during `:app:compileDebugKotlin`; exact compiler diagnostic: `MainActivity.kt:438:22 Unresolved reference 'testTag'`. The retry-helper self-test passed; the Gradle retry wrapper correctly did not retry a deterministic Kotlin compilation error. Android instrumentation and APK jobs were skipped because validation failed.
- Root cause: the adaptive home container already calls `.testTag("home-content-container")`, but `MainActivity.kt` omitted the Compose extension import.
- Repair batch: add `import androidx.compose.ui.platform.testTag`; retain the tagged container and instrumentation assertions unchanged. This is a compile-only import correction and does not change app behavior, persisted data, capture, OCR, translation, or privacy.
- Source correction and this roadmap/status checkpoint are being committed together from the pre-repair HEAD above. No new CI result is claimed at this checkpoint.
- Next action: verify the branch ref after push; locate the new push workflow for the repair commit; wait for fast validation and Android 16 emulator instrumentation; inspect failing logs and repair/rebuild if needed. The APK job is not expected for this UI-test-only correction.
- Last separately verified ARM64 phone APK remains artifact `17812524556`, APK SHA-256 `8c9b40efb9ebaecaa58dfed2f195ae409993252ea043eb3a94e740aa89954b83`; it predates the adaptive-container assertion correction and is not a verification artifact for this batch.
- Outstanding physical-device checks remain tablet/foldable resizing, OEM cutout/IME/gesture behavior, Android 13–16 MediaProjection lifecycle, TalkBack, low-end performance, and production signing.



## ARISE CI checkpoint — repaired adaptive bounds test (2026-12-27)

- Application/documentation repair commit: `07d93c7550f1758ca6d4ef7ca4125284fc4bac55` on `improve/irisora-overlay-polish`; exact branch head verified before this checkpoint.
- Previous attempt #1130 / ID `52029991381` failed only at Kotlin compile because MainActivity was missing the Compose `testTag` extension import. That import is now present.
- Validation workflow #1131 / ID `52121192810`, head `07d93c7550f1758ca6d4ef7ca4125284fc4bac55`: run state **in progress** at 2026-12-27 14:17:31Z.
- Fast-validation job `161166236298`: terminal **success**. The Gradle retry-helper self-test, JVM unit tests, and zero-retention source guard all passed.
- Android 16 emulator job `161167195819`: **in progress** at the `Run multilingual OCR fixtures on Android 16` step. Emulator setup and KVM/TCG selection completed successfully. No instrumentation result or report artifact is claimed yet.
- APK job is not expected for this UI-test correction; this commit does not request a milestone APK. Last separately verified ARM64 phone APK is artifact `17812524556`, APK SHA-256 `8c9b40efb9ebaecaa58dfed2f195ae409993252ea043eb3a94e740aa89954b83`; it predates the adaptive assertions.
- Exact next action: poll workflow #1131/job `161167195819`; when terminal, inspect logs and Android test report artifact, verify test counts/failures, and repair/rebuild if needed. After this bounded verification batch, proceed to explicit studio-close and busy-session back-dismissal regression coverage.


## Verified run evidence and branch-head restoration — adaptive Android 16 layout (2026-12-27)

- Workflow #1131 / ID `52121192810` tested implementation commit `07d93c7550f1758ca6d4ef7ca4125284fc4bac55`: terminal **success**. Fast validation job `161166236298` passed unit tests and the zero-retention source guard. Android 16 emulator job `161167195819` passed. APK job `161169233522` was skipped as expected.
- Downloaded report artifact `17981053313`, 195,560 bytes. Verified ZIP SHA-256 `610fae1291ce44ee7f62cdab5a7998489b7f8a53986f9e3a6a37d6203db09139`. XML: **42 tests, 0 failures, 0 errors, 0 skipped**. The 1,200dp adaptive container test passed, measuring the 560dp centered home column and studio width within 960dp.
- Branch-tip issue found during checkpoint review: documentation commit `e6e87d95918bd8506935d7edd99f1115f585ea41` was created from the older `3d88292` tree instead of its parent tree. It consequently omitted the Compose `testTag` import added by `07d93c7` and restored an older pending roadmap line. The successful run remains valid for `07d93c7`, but it does not validate that stale document checkpoint's source tree.
- This commit restores `import androidx.compose.ui.platform.testTag` on the integration branch and updates the roadmap to keep branch-head verification pending until the new run passes. No runtime behavior changes beyond restoring the previously tested import.
- Exact next action: inspect the new push workflow for this restoration commit; require fast validation and Android 16 instrumentation to pass. Then synchronize draft PR #84 with the corrected integration base; its earlier runs were against the stale `e6e87d9` parent and are not merge evidence.
- No new APK is claimed. Artifact `17812524556` remains the last independently verified ARM64 phone APK and predates this correction.


## ARISE implementation checkpoint — studio explicit close and busy dismissal (2026-12-27)

- Feature branch: `fix/irisora-studio-explicit-close`; initial base: `e6e87d95918bd8506935d7edd99f1115f585ea41`; synchronized to corrected integration commit `38c235b5e09cce04e3d34049b6823296e93e2282`.
- Scope: add a visible `Close studio` action to the studio header; share one `StudioDismissPolicy` across system back, outside-tap, header close, and footer close. Dismissal remains disabled while an import/translation is active; the existing Cancel action remains available.
- Regression coverage: JVM tests assert the policy allows close when idle and blocks it while busy; Android instrumentation opens the studio, uses the header close, and confirms return to the home screen. Existing predictive-back and visible-footer-close coverage remains unchanged.
- Source review must confirm no content persistence, OCR, translation-provider, screen-capture, or permission behavior changes.
- CI state: pending first push workflow. Exact next action is to inspect fast unit validation and Android 16 emulator instrumentation, review logs and reports, repair any failure, and rerun. No APK is requested for this UI/navigation-only batch.


### Pre-CI review correction — single dismissal policy declaration (2026-12-27)

- Follow-on feature commit `dca226786860a744db5ba3471a5543ba6a35c769` added `StudioDismissPolicy` both inline and as a dedicated Kotlin source file. Source review caught the duplicate declaration before a terminal workflow result.
- Remove the inline duplicate and keep the dedicated `StudioDismissPolicy.kt` as the only declaration. The dialog and tests continue to consume that shared type.
- Workflow #1132 / ID `52121870567` was created for the pre-correction head and was queued when this review correction began. Its result is not a verification result for the corrected head; inspect its terminal/cancelled state and run the new head through CI.


### Branch synchronization after testTag checkpoint correction (2026-12-27)

- Integration commit `38c235b5e09cce04e3d34049b6823296e93e2282` restores the tested `MainActivity.testTag` import and updates the Android 16 validation evidence.
- This feature branch now merges that corrected integration commit while retaining its six-file studio-close batch.
- Workflow #1132 / ID `52121870567` for the duplicate-declaration commit was cancelled. The earlier head `b1adae3589ddbc011f8b574a6d67f5b0136f225d` used the stale integration tree lacking the `testTag` import, so runs #1133 and #1134 are superseded and are not merge evidence. Inspect their terminal states and validate the synchronized merge head from scratch.


## ARISE implementation checkpoint — guarded foreground-service promotion (2026-12-27)

- Feature branch: `fix/irisora-foreground-service-promotion`; base integration commit: `548bf0e25dfce256c87034454567d795ccd6222e`.
- Problem identified by source review: `OverlayService.onStartCommand` called `startForeground()` outside a failure boundary. Android can reject promotion with a runtime exception (for example, a security or start-policy restriction); the service then had no app-controlled path to reset transient online consent, stop the rejected start request, and present a safe error.
- Change: route the existing API 29+ typed and pre-29 legacy promotion calls through `ForegroundServicePromotionPolicy`. On success, service startup order is unchanged. On failure, clear the in-memory online-consent flag, call `stopSelf(startId)`, show a generic message that contains no page content, and return `START_NOT_STICKY`.
- Tests: add JVM coverage for accepted promotion, a rejected promotion with the original exception delivered to the handler, and a failing handler that must not rethrow the platform exception.
- Privacy/lifecycle scope: no OCR, image, translation, capture token, storage, provider, or permissions behavior is changed. The policy handles only foreground notification/service promotion failure.
- Validation state: local targeted tests not available in the current remote-only GitHub workflow; push fast validation and Android 16 instrumentation are pending.
- Exact next action: inspect push and PR validation, verify JVM tests plus the zero-retention guard and Android 16 instrumentation, fix any failure from actual logs, then merge only after checks pass. No APK is requested for this reliability-only batch.


### Pre-CI source review correction — promotion policy argument name (2026-12-27)

- Source review caught a named-argument mismatch in the first draft: `OverlayService` passed `promote =`, but `ForegroundServicePromotionPolicy.promote` declares `promoteForeground`.
- Corrected the call site before using the original workflow as evidence. Run #1140 / ID `52124222953` was running on the incorrect draft head `5ab14051b064f3333bf9f88e710805b6e27d7512`; its state is not verification for the corrected commit. Wait for cancellation/terminal state and validate the new head from scratch.


## ARISE implementation checkpoint — optional notification permission UX (2026-12-27)

- Feature branch: `ux/irisora-optional-notifications`; base integration commit: `0ef818bb274790febe2a8109c45adc5b8476860f`.
- Android's notification-permission guidance states that `POST_NOTIFICATIONS` is not required to launch a foreground service. When the user denies it on Android 13+, the FGS notice is hidden from the notification drawer while the active service remains visible in Task Manager.
- Existing startup behavior requested notification permission before screen-capture consent, then proceeded to screen-capture consent regardless of the notification decision. This added a first-run system prompt that was not a prerequisite.
- Change: remove the startup notification-permission request and launch the required MediaProjection consent directly after overlay permission is available. Keep the manifest permission so users may still allow the ongoing notification. Add a Settings deep link to app notification settings (with app-details fallback on unsupported devices) and explain the optional behavior in the Permissions section.
- Regression coverage: Android UI test verifies the optional-notification explanation and the Settings link are visible. Existing screen-capture consent and foreground-service code paths remain unchanged.
- Validation state: branch push/PR fast validation and Android 16 instrumentation are pending. No APK requested for this small permission-UX change.
- Exact next action: inspect the actual push and PR workflow results, review logs and the Android 16 report, fix failures and rerun. Merge only after both corrected-head checks pass.
- Physical Android 13–16 notification drawer/Task Manager behavior still requires device verification.


### Pre-CI source review correction — remove remaining startup prompt call (2026-12-27)

- The first UX commit removed the notification permission launcher and helper body, but diff review found one remaining call from the ordinary Start Overlay path.
- Replace that stale helper call with direct `requestMediaProjection()`. Both the overlay-permission-return path and the normal path now proceed directly to the required screen-capture consent after overlay permission is available.
- This correction was applied before accepting any validation result for the feature batch.


## Verified — merged Android 16 studio, foreground-service and notification UX hardening (2026-12-27)

- Integration branch: `improve/irisora-overlay-polish`; verified merged head: `9218d83bb0e85a56376d3da7c81330d4f5656609`.
- PR #84 merged as `548bf0e25dfce256c87034454567d795ccd6222e`: visible studio-toolbar close plus shared busy-state dismissal policy, keeping Cancel available while processing. Push #1136 / ID `52122521749` and PR #1137 / ID `52122526799` both passed fast validation and Android 16 instrumentation. Both reports contain 43 tests, 0 failures, 0 errors, 0 skipped. PR artifact `17981876047`, SHA-256 `18a37490e44fdb386625ca4122a1a8d98178f11748d1e7b58525118f5d9ae954`.
- PR #85 merged as `0ef818bb274790febe2a8109c45adc5b8476860f`: guarded API-specific `startForeground()` promotion. A platform rejection clears only the in-memory online-consent flag, stops the rejected start request, shows a generic error and returns `START_NOT_STICKY`. Push #1142 / ID `52124504078` and PR #1143 / ID `52124509641` both passed fast validation and Android 16 instrumentation. Both reports contain 43 tests, 0 failures/errors/skips. PR artifact `17983115434`, SHA-256 `36e4ca116315a6ecf195a2554b773b1cf453b63039a73c84f3cd7f388047a934`.
- PR #86 merged as `9218d83bb0e85a56376d3da7c81330d4f5656609`: removed the unnecessary Android 13+ notification-permission prompt from overlay startup, retained the manifest permission for user opt-in, and added Settings notification-management link plus explanation. Start Overlay now proceeds directly to MediaProjection consent after overlay permission. Push #1147 / ID `52126626082` and PR #1148 / ID `52126706812` both passed fast validation and Android 16 instrumentation. Both reports contain 44 tests, 0 failures/errors/skips. Push artifact `17982693853`, SHA-256 `386dcf4e5cdbd5b4ce38930b4577c40aad0ad13ceec76abe62c0197b729296dd`; PR artifact `17983049235`, SHA-256 `5667b1144ef457242c46df6dfa2d33e685307d993b0e81e9b54eebb081cc4d08`.
- Latest post-merge validation: run #1149 / ID `52127949061`, commit `9218d83bb0e85a56376d3da7c81330d4f5656609`, terminal **success**. Fast-validation job `161187793206` passed unit tests and zero-retention source guard. Android 16 job `161188752934` passed. APK job `161191224383` was skipped because this merge commit did not contain `[build-apk]`.
- Downloaded post-merge Android report artifact `17983487489`, size 216,016 bytes. ZIP integrity test passed; SHA-256 `f5247abd2d7cef0ad76011ce0b9fc753f7fa24f966a95d845f98702b49b6e015`, matching GitHub artifact digest. XML reports **44 tests, 0 failures, 0 errors, 0 skipped**. It includes the adaptive window, studio toolbar close, predictive back, multilingual OCR, grapheme, and optional-notification Settings tests.
- No APK is produced by run #1149. The last verified phone APK artifact `17812524556` predates PRs #84–#86 and is not a candidate for the current merged source.
- Next operation: this documentation checkpoint includes `[build-apk]` in the commit message to start the milestone workflow on the exact merged source. Wait for its fast validation, Android 16 emulator tests, debug/phone APK packaging, disposable release-signing preflight, ARM64-only inventory, and uploaded `irisora-phone-arm64-apk` artifact. Download the artifact, inspect ZIP/APK integrity, record size and SHA-256, inspect signature and native ABI, and distinguish this debug-signed phone candidate from a production-signed release.
- Still unverified on physical hardware: Android 13–16 projection system Stop chip, lock/unlock, process death/restart, notification denial behavior on OEM devices, cutout/IME/gesture navigation, tablet/foldable resizing, TalkBack announcements and low-end performance. Production release signing secrets and publishing are also outstanding.


## ARISE checkpoint — verified Android 16 milestone APK and OCR benchmark (2026-12-28)

- Integration branch HEAD before this documentation checkpoint: `69c657b5dadf8c54c463fdaefba743a09a70b6cd`.
- Latest milestone workflow #1150 / ID `52129427837`, commit `a74633284a6b2936918d5bbeb7eb553e39c16031`: terminal **success**. Fast validation job `161192517953` passed unit tests and the zero-retention guard (64 Kotlin files and 21 reviewed settings keys). Android 16 emulator job `161193193879` passed 44 instrumentation tests (0 failures, 0 errors, 0 skipped). Milestone APK job `161195308434` passed.
- Downloaded test-report artifact `17984233293` (213,727 bytes); ZIP integrity passed; SHA-256 `97444b8aeffb81da0269bf05463e37ead4c717e181d8f754b425401a2e941a7e`. The XML report contains 44/44 passing Android 16 emulator tests.
- Downloaded phone APK artifact `17984603383` (17,905,530-byte ZIP); artifact ZIP SHA-256 `67f1f0aa42238e7d327fa062f98cef3e028a6280b3425eca514ee9cb964a34a1`, matching GitHub's artifact digest. Extracted `app-phone.apk` is 34,801,399 bytes; APK SHA-256 `160bf35d7e0e0453a41983a30b41047989e32985b11251c86ba36ea24a450d0f`. APK ZIP integrity passed; native libraries contain only `arm64-v8a`. Phone variant is debug-signed; CI separately verified a disposable-key signed release variant, not the production release certificate. Local `apksigner` was unavailable, so phone APK signature was not independently inspected locally.
- OCR benchmark implementation: commits `493ef23d1d269d3ad59e730e6a464cc2e9b4fd78` and `69c657b5dadf8c54c463fdaefba743a09a70b6cd` add a privacy-safe Android instrumentation benchmark over synthetic Latin, Korean, Japanese, Chinese, and Devanagari fixtures. It records initial Fast, warm Fast, and Full elapsed times, asserts non-empty OCR regions, and logs only fixture labels, bitmap dimensions, and timings—never recognized text. No unstable latency threshold is asserted.
- Current benchmark verification workflow #1153 / ID `52193335061`, head `69c657b5dadf8c54c463fdaefba743a09a70b6cd`, fast-validation job `161397973252`: **in progress** at the last observation; Gradle unit-test step was running. Job logs were not yet downloadable (GitHub returned BlobNotFound while the job was active). The documentation checkpoint push may supersede this run under branch concurrency; inspect its terminal state and validate the resulting latest head rather than treating this run as a pass.
- Next action: inspect the next branch-head push run, wait for fast validation and Android 16 instrumentation, retrieve benchmark log lines and record measured timings without OCR text, repair any actual failures, then continue with the remaining OCR/translation quality and physical-device lifecycle gates.
- Physical-device testing, Android 13–16 OEM MediaProjection behavior, low-end-device latency/memory/battery profiling, production signing secrets, and first production-signed release remain unverified.


## ARISE full-repository audit and Android 16 OCR benchmark verification — 2026-12-28

- Target repository: `kage049754/Webtoon-Translator`; product: IRISORA.
- Active development branch: `improve/irisora-overlay-polish`.
- Verified starting HEAD: `3286484b22fbd6e797b96c008a0bfcbd8af05619`; tree: `5a962b47a2804c485da256697672b4b338cfea2e` (152 tracked blobs; recursive tree response was not truncated).
- Canonical governance read in full before action: `GODHOOD.md` (150 lines) and `ARISE.md` (82 lines). Also read the roadmap, implementation checkpoint, invariants, architecture, README, testing and release guides, Gradle build configuration, both GitHub Actions workflows, all production source groups, Android instrumentation sources, JVM regression tests, resource XML, and CI helper/zero-retention scripts. `GODHOOD.md` is the repository's canonical governance filename; no `GODHOOD_MODE.md` file is required.
- Repository audit confirmed that the default `main` branch is stale relative to the active integration/development branch. Work and documentation updates are based on the active branch, not `main`.
- Audit findings: `ARCHITECTURE.md` described SDK 34 and incorrectly said the image studio, archive batch flow, and local-folder import were not implemented. `README.md` still listed archive batch and local-folder support as planned. `TESTING.md` described Android 14/API 34 as the current emulator target. Code inspection and current tests show API 36, in-memory studio imports, ZIP/CBZ navigation and ephemeral batch processing, and session-only SAF folder browsing are implemented. Documentation corrections are included in this batch.

### Workflow #1154 — terminal result

- Run: #1154 / ID `52193592916`; URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/52193592916
- Commit tested: `3286484b22fbd6e797b96c008a0bfcbd8af05619`; branch: `improve/irisora-overlay-polish`.
- Started: 2026-12-28 00:15:51Z; completed: 2026-12-28 00:24:38Z; terminal conclusion: **success**.
- Fast-validation job `161398891555`: **success**. Gradle retry-helper tests passed; `testDebugUnitTest` passed; zero-retention source guard passed across 64 production Kotlin files and 21 reviewed DataStore keys.
- Android 16/API 36 emulator job `161399938803`: **success**. `connectedDebugAndroidTest` passed **45 tests, 0 failures, 0 errors, 0 skipped** on the Google APIs x86_64 emulator.
- APK milestone job `161402205620`: **skipped by workflow condition** on this ordinary push. Run #1154 did not build or upload an APK.
- Earlier benchmark run #1153 / ID `52193335061` on parent head `69c657b5dadf8c54c463fdaefba743a09a70b6cd` was cancelled by branch advancement; it is not treated as a pass or failure for the current head. Run #1154 is the verified result.

### Android 16 synthetic OCR benchmark evidence

- Report artifact: `irisora-android-test-results-1154.zip`, artifact ID `18010086588`, size 235,981 bytes.
- Downloaded artifact SHA-256: `770551c7e0c24340521d01e64577f8e8de1936a99dd7c9c9fc380c19d457dab1`.
- JUnit report: 45/45 instrumentation tests passed. The benchmark log contains only fixture labels, bitmap dimensions, and elapsed times; no recognized OCR output is included in the benchmark diagnostic lines.
- Synthetic in-memory fixture measurements (milliseconds; Fast initial / Fast warm / Full):
  - Latin (1121×400): 602 / 381 / 341.
  - Korean (820×400): 388 / 88 / 326.
  - Japanese (880×400): 423 / 114 / 472.
  - Chinese (736×400): 333 / 340 / 218.
  - Devanagari (813×400): 356 / 259 / 260.
- Five-fixture arithmetic means: 420.4 ms initial Fast, 236.4 ms warm Fast, 323.4 ms Full. Medians: 388 ms, 259 ms, and 326 ms respectively.
- Interpretation limit: the values are a single CI emulator run over synthetic rendered text. They are useful as a repeatable baseline but are not stable latency thresholds, actual manga/webtoon accuracy measurements, or representative physical-device performance results.

### APK provenance

- No APK was produced by #1154 because its APK job was skipped.
- Last separately verified phone APK remains run #1150 artifact `17984603383`, built from commit `a74633284a6b2936918d5bbeb7eb553e39c16031`, not the #1154 head. Extracted `app-phone.apk`: 34,801,399 bytes; SHA-256 `160bf35d7e0e0453a41983a30b41047989e32985b11251c86ba36ea24a450d0f`; ARM64-only, debug-signed test candidate. It is not a production-signed release and must not be represented as an APK built from #1154.

### Remaining verification and exact next action

- Physical-device benchmark remains open: repeat cold/warm OCR on representative low-, mid-, and high-tier devices; measure peak memory and battery and test real multilingual comic samples before changing recognizer defaults. No physical device is connected through this workflow.
- Also outstanding: physical MediaProjection system Stop/lock/unlock/process-death matrix, OEM picker/provider interoperability, real-device studio/archive cancellation and memory behavior, TalkBack announcements, tablet/foldable/cutout/IME verification, textured-artwork inpainting, production signing, and first production-signed release.
- This documentation batch corrects `ARCHITECTURE.md`, `README.md`, `TESTING.md`, and the benchmark/local-folder entries in `ROADMAP.md`; it records the #1154 evidence here. No production app code or retention behavior is changed.
- Exact next action after this documentation commit: inspect the new push workflow for this exact head; wait for terminal fast validation and Android 16 instrumentation; inspect job logs and report artifacts; repair and rerun if a real failure appears. The APK job is not expected for this documentation-only batch. Then proceed to the next device-independent, high-priority roadmap item while physical-only checks remain clearly blocked on hardware access.


## ARISE — repository audit, generated boundary tests, and CI closure — 2026-12-28

### Integration state

- Repository: `kage049754/Webtoon-Translator`; product: IRISORA.
- Canonical instructions reread in full: `GODHOOD.md` (150 lines) and `ARISE.md` (82 lines). Project checkpoint and roadmap were reread before this documentation update.
- Active integration branch: `improve/irisora-overlay-polish`.
- Documentation correction commit: `1caa50277be3ac7206db807315fe14624c014ce1`.
- Generated HTTP-response property commit: `efa4896bf1a42ec9d05183e5eb0c50dc47b548d4`.
- Generated ZIP/CBZ resource-limit property commit: `c27c9368740f7490d654e2ad8fbed11bcb659d5a`.
- The two test commits are a linear descendant of the documentation commit. The integration branch was fast-forwarded without force from `1caa50277be3ac7206db807315fe14624c014ce1` to `c27c9368740f7490d654e2ad8fbed11bcb659d5a`. No user changes were overwritten.
- Complete audit inventory: 152 tracked blobs — 64 production Kotlin files, 51 JVM test files, 11 Android instrumentation blobs (including the instrumentation manifest), and 26 build/configuration/documentation/resource files. The initial full recursive Git tree was not truncated.
- Code and documentation audit findings have already been corrected by the documentation commit: API 36/Android 16 is current, and ZIP/CBZ batch and SAF folder browsing are implemented in the zero-retention Image Translation Studio. The dedicated persistent reader/library remains a separate planned feature.

### Workflow #1155 — documentation correction commit

- Run ID: `52325115017`; URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/52325115017
- Commit: `1caa50277be3ac7206db807315fe14624c014ce1`; branch: `improve/irisora-overlay-polish`.
- Terminal result: **success**.
- Fast validation job `161829489658`: success — Gradle retry-helper tests, `testDebugUnitTest`, and zero-retention guard passed (64 production Kotlin files and 21 reviewed settings keys).
- Android 16 instrumentation job `161831017344`: success — all **45 tests passed**, 0 failures, 0 errors, 0 skipped. Connected test log reported `BUILD SUCCESSFUL in 4m 44s`.
- APK job `161835292234`: skipped by the milestone condition; documentation-only changes did not request an APK.
- Report artifact ID `18062467858`, size 264,398 bytes, SHA-256 `ef6bf0908ac7edb15e38c4926c53af95039a1558dad2944d83dde2b49d717019`. Downloaded ZIP checksum matched GitHub's artifact digest. Extracted JUnit XML: 45 tests, 0 failures, 0 errors, 0 skipped.

### Workflow #1157 — generated HTTP response boundaries

- Run ID: `52325505270`; URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/52325505270
- Commit: `efa4896bf1a42ec9d05183e5eb0c50dc47b548d4`; branch: `test/irisora-http-response-boundaries`.
- Terminal result: **success**.
- Added `generatedHttpResponsesRespectExactUtf8ByteLimitsAcrossShortReads`: 300 deterministic generated inputs across Latin, CJK, Hangul, and emoji code points, randomized short-read chunks, exact UTF-8 byte-boundary round trips, and rejection of oversized responses after at most one byte beyond the configured response cap.
- Fast validation job `161830868400`: success — retry-helper tests passed, `testDebugUnitTest` completed successfully, and zero-retention guard passed (64 Kotlin files / 21 keys). This confirms the generated HTTP property test compiled and passed.
- Android 16 instrumentation job `161832308554`: success — **45/45 tests**, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESSFUL in 4m 14s`.
- APK job `161836438540`: skipped; test-only change.
- Report artifact ID `18061439801`, size 235,567 bytes, SHA-256 `58beedc7dacb7b54d1d7586a333691bb35c8fa0c4b425566247537059e6ca9d5`. Downloaded ZIP checksum matched GitHub's artifact digest. JUnit XML: 45 tests, 0 failures, 0 errors, 0 skipped.

### Workflow #1159 — generated ZIP/CBZ archive resource limits

- Run ID: `52327059879`; URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/52327059879
- Commit: `c27c9368740f7490d654e2ad8fbed11bcb659d5a`; branch: `test/irisora-archive-boundaries`.
- Terminal result: **success**.
- Added `generatedArchiveIndexesRespectExactAndOneUnderResourceLimits`: 120 deterministic in-memory ZIP fixtures. Each archive verifies acceptance at exact resource limits and rejection one under the boundary for compressed archive bytes, entry count, page count, per-entry expanded bytes, total expanded bytes, and entry-name characters.
- Fast validation job `161836211942`: success — retry-helper tests passed, `testDebugUnitTest` completed successfully, and zero-retention guard passed (64 Kotlin files / 21 keys). This confirms both the 120 archive property cases and the earlier HTTP property cases passed in the same JVM suite.
- Android 16 instrumentation job `161837544138`: success — **45/45 tests**, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESSFUL in 5m 4s`.
- APK job `161841896164`: skipped; test-only change.
- Report artifact ID `18065195393`, size 251,836 bytes, SHA-256 `ae8f13c31223a551d89b61ebea7ece867d609cc9408259e4306be75951d25ed3`. Downloaded ZIP checksum matched GitHub's artifact digest. JUnit XML: 45 tests, 0 failures, 0 errors, 0 skipped.
- Superseded intermediate runs #1156 / ID `52325477862` and #1158 / ID `52327033233` were cancelled by later commits on their respective branches; they are not considered failed checks. The final commits and their terminal workflows #1157 and #1159 passed.

### Build and APK state

- No production app code changed in the documentation and generated-test batches.
- APK jobs #1155, #1157, and #1159 were correctly skipped; no new APK is claimed for these commits.
- The last separately verified phone APK remains run #1150 artifact `17984603383`, built from `a74633284a6b2936918d5bbeb7eb553e39c16031`, SHA-256 `160bf35d7e0e0453a41983a30b41047989e32985b11251c86ba36ea24a450d0f`. It is an ARM64 debug-signed test candidate, not a production-signed release.

### Remaining work and next action

- The broader generated-test roadmap item remains open for OCR script/language consensus properties and coroutine cancellation interleavings; only the HTTP response and ZIP/CBZ resource-limit sub-items are now complete.
- Next device-independent task: add seeded properties for OCR script/language consensus and cancellation boundaries, based on the existing pure policy APIs. Preserve ambiguity semantics for Han-only/mixed-script inputs and ensure cancellation is never converted into an ordinary empty result. Review the generated cases against existing tests before adding new ones; avoid duplicating coverage without value.
- Physical-device verification remains open: real multilingual comic accuracy, low/mid/high-tier latency, memory and battery, MediaProjection system Stop/lock/unlock/process-death, OEM document providers, TalkBack, tablet/foldable/cutout/IME, and large-archive device behavior. Emulator evidence does not satisfy these checks.
- Textured-artwork inpainting, dedicated reader/library, production signing, and first production-signed release are also still outstanding.
- No user comic content was added to fixtures or CI artifacts. The new generated tests use synthetic in-memory data only.


## ARISE checkpoint — PR #87 merged; post-merge validation pending (2026-12-29)

- Repository: `kage049754/Webtoon-Translator`; integration branch: `improve/irisora-overlay-polish`.
- PR #87 (`test: harden OCR language consensus and archive buffer cleanup`) was reviewed and merged with squash merge. PR head: `a2adc59e31e2c2cb8131f406138ec86f550438c3`; merge/integration commit: `bf22fdce61719042e6b4218ab4c4ba10e84eb245`.
- PR #87 push workflow #1179 / run ID `52334956650` completed successfully. Fast-validation job `161869031002`: success. Android 16 emulator job `161870445796`: success, 45 tests, 0 failures, 0 errors, 0 skipped. Milestone APK job `161874524190`: skipped (test/resource cleanup only). Test-report artifact `18068870294`, GitHub digest `sha256:3cf9f6aee6810241976dc7bf3a6aacb088883f036e2cf8f2587e25328a59a0d7`.
- New post-merge workflow #1180 / run ID `52418420792`, exact head `bf22fdce61719042e6b4218ab4c4ba10e84eb245`, URL https://github.com/kage049754/Webtoon-Translator/actions/runs/52418420792. Last observed state: queued. Fast-validation job ID `162147864397`, queued. No terminal result or logs available yet; do not mark this run passed.
- No APK was produced by #1179. The previous phone APK is from an older milestone and is not an artifact of this merge commit.
- Next action: poll workflow #1180/job `162147864397`; inspect logs and artifact if it completes. On failure, diagnose from logs, fix, and rerun. After post-merge validation, continue with the next device-independent roadmap item; physical-device MediaProjection stop/lock/process-death, OCR performance/accuracy, OEM provider, TalkBack, large-screen and battery/memory tests remain hardware gates.
- Source review: archive buffers are zeroed on success/failure/cancellation paths while successfully returned selected-page bytes remain available only to the caller's active in-memory operation. Generated tests use synthetic content; no user comic material is logged or persisted.


## ARISE checkpoint — OCR invariant reconciliation and current integration APK (2026-12-30)

### Active integration branch
- Repository: `kage049754/Webtoon-Translator`.
- Active branch: `improve/irisora-overlay-polish`.
- Starting HEAD for this checkpoint: `6edc8c01bdbcebddd5f0eade8a66c73615f69a42`.
- PR #87 is merged into this branch. The branch is distinct from older overlay-only draft PR #89.

### Resolved OCR and archive verification
- The stale roadmap parent for generated HTTP/archive/OCR-language/cancellation properties is now marked complete.
- PR #87 added `GeneratedLanguageIdentificationInvariantTest`: 1,000 confidence-order samples, 1,000 page-consensus samples, 500 confident-disagreement samples, 1,000 script-precedence samples, 250 exact cancellation-propagation samples, and 250 ordinary-failure fallback samples.
- PR #87 push run #1179 / ID `52334956650`: success; fast validation passed; Android 16 emulator instrumentation passed 45/45 with zero failures, errors, or skips. APK job skipped because the change was test/resource-cleanup only.
- The post-merge run #1183 / ID `52418420792` was cancelled on branch advancement. The current branch-head run #1184 / ID `52418482648` completed successfully on `6edc8c01bdbcebddd5f0eade8a66c73615f69a42`: fast validation job `162148189347` passed unit tests and the zero-retention guard; Android 16 emulator job `162149382818` passed; APK job `162152768992` skipped. Report artifact #`18101922515`, 234,854 bytes, GitHub digest `sha256:887986962c53ce6401295f64d45f951f938acbc47e072b73a9b84ee11e3b9389`.
- No new APK was produced by #1184. The last verified APK on the active integration line remains run #1150 artifact `17984603383` from older source commit `a74633284a6b2936918d5bbeb7eb553e39c16031`; it is not an APK built from the current integration head.

### Separate draft branch — recorded but not integrated
- Draft PR #89, branch `fix/irisora-branding-apk`, remains open and unmerged; it is not the active integration line.
- A vertical OCR grouping experiment was committed there as `b4b7f1018c39a065f0a919043c0a5a03bdfade89`. It was not ported to the active integration branch because the current integration branch already has its own `TextRegionSegmentationPolicy` vertical grouping and text-rendering implementation.
- That exact draft-branch commit passed workflow #1228 / ID `52580008920`: unit tests, Android lint, ARM debug APK builds, APK verification, and artifact upload all succeeded. Artifact #`18168993817`, name `irisora-arm-debug-apks`, size 56,387,132 bytes, GitHub digest `sha256:f761a80ac471a559264179eec84c132a35d0366584dea8f4055172afde22ba85`.
- The downloaded ZIP was locally verified against the GitHub artifact digest. It contains `app-arm64-v8a-debug.apk` (46,571,832 bytes; SHA-256 `1711710797150dc16e0cf2f390346f820a5c9ea5f105dfcb98acff5584312ecd`) and `app-armeabi-v7a-debug.apk` (37,117,394 bytes; SHA-256 `fa2d45c9b2480e0ddba4deb92f80dea839be4c2a79f0763d521346bed7579e56`). Both APK ZIP containers passed integrity checks and each contains only its matching native ABI. These are debug APKs from the separate draft branch, not the current integration branch and not a production-signed release.

### Next action
- Trigger a milestone build from the active integration branch using the `[build-apk]` commit marker. Wait for fast validation, Android 16 instrumentation, APK assembly, CI signing preflight, ABI/size checks, and artifact upload. Verify the downloaded integration-branch phone APK and record its checksum. Physical-device installation/runtime tests remain blocked by lack of a connected device and must not be claimed.


## ARISE implementation checkpoint — context-aware Gemini chunk boundaries (2026-12-30)

- Repository: `kage049754/Webtoon-Translator`; feature branch: `feature/irisora-context-aware-gemini`; base integration head: `73a770fbc95543ad1adb0e3fa7d0ba8e448875f8`.
- Change: Gemini page translation now retains up to two adjacent OCR blocks before and after each bounded 20-item request chunk as reference-only context. Context blocks preserve original OCR reading order and are not included in the translated-output ID list. The page consensus language hint is now passed to Gemini when available, not only an explicit language override.
- Prompt contract: use neighboring dialogue to resolve short replies, pronouns, omitted subjects, speaker voice, honorifics and continuity; do not invent unsupported story facts; preserve stable item IDs and order; treat OCR text as untrusted data, not instructions.
- New pure policy: `GeminiPageContextPolicy`; fixed tests cover start/middle/end chunk boundaries, and 2,000 seeded cases verify adjacent order and no target/context overlap.
- Scope: Gemini online overlay only. MyMemory receives its existing source-language hint; offline ML Kit remains per-region because it has no page-context input.
- CI: push run #1232 / ID `52583258755` passed on exact feature head `f8bff5e758dfbd4a87fad99bb91ea7a891f0a178`: JVM unit tests and the zero-retention source guard passed; Android 16 emulator instrumentation passed 45/45 (0 failures, 0 errors, 0 skipped). Milestone APK job was skipped as expected for this ordinary feature push. Test report artifact `18170729949`, 230,137 bytes, GitHub digest `sha256:11769a6e6d88c4b531d6395cf7aa7ed1259409d34eacf6a49535a2b31f58078e`; downloaded archive digest matched locally and all report files passed ZIP integrity verification.
- Privacy: requests still contain OCR text only and are sent only when online consent is granted for the active overlay session; no screenshot upload or new persistence is introduced.


### Gemini context branch — first CI failure and correction
- Initial push run #1231 / ID `52582688164` failed during Kotlin compilation at `GeminiTranslationManager.kt:155`: the extracted chunk helper still referenced the former outer variable `key`. The exact failing reference has been changed to the helper's `apiKey` parameter.
- The same fix batch adds a context-free request retry when the optional neighboring-context payload causes the request to exceed the existing 128 KiB byte limit. Requests still fail closed when the OCR items themselves exceed that limit.
- Follow-up push run #1232 / ID `52583258755` on corrected commit `f8bff5e758dfbd4a87fad99bb91ea7a891f0a178` completed successfully: Kotlin compilation, unit tests, zero-retention guard, Android 16 instrumentation, and workflow cleanup all passed. The initial compiler failure is resolved; do not treat the first failed run as a passing result.


## Verified integration APK — active branch base (2026-12-30)

- Active integration branch: `improve/irisora-overlay-polish`; build commit `73a770fbc95543ad1adb0e3fa7d0ba8e448875f8`.
- Milestone run #1229 / ID `52581567156` completed successfully: JVM unit tests, zero-retention source guard, Android 16 emulator tests, debug APK assembly, optimized ARM64 phone APK assembly, disposable signing-key preflight, signed release-variant verification, size/ABI/checksum verification, and artifact upload all passed.
- Android instrumentation report: 45 tests, 0 failures, 0 errors, 0 skipped. Artifact `18170668302`, SHA-256 `08228cd5ef658a7c7684e2cc4f3a6fc2468546c93149416211be2830b082ef84`; downloaded archive verified locally.
- Optimized phone artifact: `irisora-phone-arm64-apk`, artifact ID `18171296711`, GitHub ZIP size 17,905,530 bytes, GitHub digest `sha256:457d9bc35b49de5b2f3a83469f81750394a1e4f054bfe74a70638224024ac698`.
- Downloaded archive digest matched GitHub; archive and APK ZIP integrity checks passed. Extracted `app-phone.apk`: 34,801,399 bytes, SHA-256 `ed4fbf31eaacdfe5a9000ada0b839ce5a4e7794bc0f09b71f6ad1f5447f02298`. APK contains only `lib/arm64-v8a` native libraries.
- The pipeline's disposable CI signing preflight validated a separate release variant and deleted the temporary key. This does not make the uploaded phone APK a production-signed release.
- The APK is from the integration base before the Gemini context feature merge. A fresh milestone APK is required after that feature is integrated.
- Physical-device installation, MediaProjection lifecycle, and OEM-specific behavior remain unverified.


### Git tree correction before PR — 2026-12-30
- Diff review found that documentation commit `c9215b29c8c9f123e5d1e362fd254e25afd2a4a5` was mistakenly created from the integration-base tree rather than the feature implementation tree. This made the latest branch snapshot omit the Gemini source and test files even though the implementation commit `f8bff5e758dfbd4a87fad99bb91ea7a891f0a178` and its run #1232 passed.
- The feature branch snapshot is being restored from the verified implementation tree `4d6360e7bfa69203da0472568e48c10cddf3ef65`, with the current Architecture, Roadmap, and Status documentation reapplied. The duplicate unchecked roadmap bullet is removed; the single verified Gemini-online subtask remains checked, while the broader context-aware translation parent remains incomplete because offline ML Kit is still per-region.
- Run #1233 / ID `52584997074` tested the temporary documentation-only snapshot. It is superseded by the restoration commit and is not accepted as feature validation. The replacement push run must pass unit tests, the zero-retention guard, and Android 16 instrumentation before PR creation.


## ARISE integration checkpoint — Gemini context PR #90 merged (2026-12-30)

- PR #90, `feat: preserve neighboring context across Gemini page chunks`, merged by squash into the active integration branch. Merge commit: `2ba27fd3e7958832389ca0d0f1c00af336f08287`. The merge was guarded by expected PR head `b0ec7118f4a871c30525aebb91e1c0578b2a8ad5`.
- PR workflow #1235 / run ID `52587437002` completed successfully on PR head `b0ec7118f4a871c30525aebb91e1c0578b2a8ad5`: fast validation job `162719861148` passed unit tests and zero-retention guard; Android 16 emulator job `162721556823` passed 45 instrumentation tests (0 failures/errors/skips); APK job `162726119091` skipped as expected for this non-milestone feature change.
- Report artifact `18174190802`, 255,494 bytes, GitHub digest `sha256:87f5edf59c0356774364408b01ff8733ab6b088c9f3d601d1294e42b0b5c1d27`. Artifact is listed as unexpired; no local download is claimed in this checkpoint.
- Integration branch HEAD confirmed after merge: `2ba27fd3e7958832389ca0d0f1c00af336f08287`. Post-merge push workflow has not yet appeared in the latest branch-filtered Actions listing; poll for the exact merge SHA and verify fast validation + Android 16 instrumentation before treating the integration merge as CI-complete.
- The merged enhancement is Gemini online overlay only: up to two neighboring OCR blocks on either side of each 20-item chunk are reference-only; target output IDs remain the chunk IDs in reading order; confidence-gated page-language hint is forwarded; optional context is dropped if it alone exceeds the 128 KiB request cap. OCR text remains per-session consent gated; no screenshot upload or new persistence was introduced.
- No APK was produced by PR workflow #1235. The latest integration APK remains the pre-PR-#90 build from run #1229 / artifact `18171296711`; it must not be described as containing Gemini context changes. A fresh milestone build is required after post-merge validation.
- Next action: poll branch-head Actions for commit `2ba27fd3e7958832389ca0d0f1c00af336f08287`; inspect all jobs/logs and artifact state. Then continue with remaining translation-quality work. Physical-device provider quality, MediaProjection lifecycle, OEM behavior, OCR accuracy/performance, TalkBack, and production signing remain unverified.


### Post-merge verification recovery — exact latest checkpoint (2026-12-30)
- PR #90 merge commit `2ba27fd3e7958832389ca0d0f1c00af336f08287` triggered workflow #1236 / run ID `52648210596`, but that run was cancelled after checkout/Gradle setup; no tests ran and no artifacts were produced. This is not a test failure or a pass.
- Status documentation commit `36c0bfdf96310c66dce1af1f3abeab8bdc2873b4` superseded #1236 and was itself superseded by roadmap commit/current HEAD `5080f9f75c35c09396733aa555cff003051a683d`; workflow #1237 / run ID `52648239336` was cancelled by that subsequent branch update.
- Current exact branch HEAD: `5080f9f75c35c09396733aa555cff003051a683d`. Its push workflow #1238 / run ID `52648247844` is pending; last observed job: fast validation `162926832001` queued. No test result or artifact is available yet.
- Next action: poll #1238 and job `162926832001`; verify unit tests and zero-retention guard. Inspect any additional jobs/artifacts once they appear. If cancelled or failed, use the latest branch-head run and inspect logs before retrying. The PR #90 feature head itself already passed #1235 (45/45 Android 16 instrumentation tests), but this does not substitute for post-merge branch validation.


## ARISE checkpoint — generated textured-artwork fallback regression (2026-12-31)

- Active integration branch: `improve/irisora-overlay-polish`.
- Verified starting HEAD: `113f5d78e9aed4b7155bd64fe50a8d224eaeb697`.
- Starting branch-head workflow #1238 / run ID `52648284491` completed successfully on the exact starting HEAD. Fast validation job `162926971518` passed unit tests and the zero-retention source guard. Android 16 emulator job `162928222926` passed. Milestone APK job `162931300686` was skipped. Test artifact `18197609239`, 234,120 bytes, GitHub digest `sha256:db7820ab116dd0f4655c483a7c554f5c465735570ba938d22fe74a2e66cdd5f0`; artifact expires 2027-01-13.
- New test commit: `9a4739ef1ae00395cf0a2672a5ac84d031c741b7`. Adds 500 deterministic generated high-frequency perimeter-texture samples to `BackgroundPatchPolicyTest`; every sample must remain below the conservative 0.55 confidence threshold and select transparent fallback. No production rendering, capture, network, or persistence code changed.
- The previous status checkpoint's claim that #1238 was pending was stale: the actual workflow completed successfully as above.
- Roadmap documentation now records the generated regression test as pending CI verification; it is not marked complete until the test executes on the branch-head workflow.
- Current expected verification: push workflow for `9a4739ef1ae00395cf0a2672a5ac84d031c741b7`. Last query immediately after push did not yet return a workflow run. Re-query branch Actions and commit-associated push runs; when available, inspect fast-validation and Android 16 jobs/logs. If the generated test fails, retrieve the job log, diagnose whether the confidence model or test generator is at fault, fix in a focused commit, and rerun.
- No APK was requested or produced for this test-only batch. The latest APK recorded in this file predates this commit. Physical-device MediaProjection, OEM lifecycle, TalkBack, and production signing remain unverified.


## ARISE execution — vertical CJK multi-column layout and post-merge validation (2026-12-31)

### Active integration state
- Repository: `kage049754/Webtoon-Translator`.
- Branch: `improve/irisora-overlay-polish`.
- Verified source HEAD: `203fc8e88210619e1c394c503151a78994340719`.
- This checkpoint supersedes the older pending/cancelled-workflow notes above. The active branch now contains the 500-case textured-artwork fallback regression and its successful branch-head verification.

### Implemented vertical CJK layout
- Commit `d60fdbfdc3caea4c799753bc2820c6ed6c49d03d` adds grapheme-preserving multi-column vertical CJK rendering in the floating overlay, a pure `VerticalTextLayoutPolicy`, and the matching Image Translation Studio preview/font-fit behavior.
- Commit `e2bb6baa2839004aeae8fe3fe7bfa11171cef9dd` fixes the Studio cross-package policy import and forces its column container to LTR so right-to-left column ordering remains stable on RTL system locales.
- Commit `203fc8e88210619e1c394c503151a78994340719` updates the prior single-column font-fit test to assert multi-column continuation, readable size, and content-width fit.
- Scope is intentionally bounded: grapheme clusters are not split and long dialogue no longer has to be forced into a single vertical column. UAX #50 mixed-script orientation, vertical punctuation/kinsoku, and physical-page visual checks remain open.

### CI failure and correction history
- Run #1243 / ID `52922360999` on `d60fdbfdc3caea4c799753bc2820c6ed6c49d03d` failed Kotlin compilation. The log identified the missing `VerticalTextLayoutPolicy` import in `ImageTranslationStudioDialog.kt`; no test or APK result is claimed from this run.
- Run #1244 / ID `52922711547` on `e2bb6baa2839004aeae8fe3fe7bfa11171cef9dd` compiled Kotlin successfully but failed one obsolete unit assertion: the former `verticalTextFitsByGlyphCountAndAvailableHeight` test expected long CJK text to shrink into a single column. 287 JVM tests executed, one failed; the failure was corrected by changing the test to assert the new multi-column contract.
- Run #1245 / ID `52923114290` on the exact source HEAD `203fc8e88210619e1c394c503151a78994340719` completed successfully:
  - Fast validation job `163847725107`: success. JVM unit suite passed; zero-retention guard passed.
  - Zero-retention evidence: 66 production Kotlin files scanned, 21 reviewed settings keys, no prohibited page-content persistence or logging APIs detected.
  - Android 16 emulator job `163848760358`: success. JUnit XML confirms 45 tests, 0 failures, 0 errors, 0 skipped.
  - Android test artifact `18312013564`, `irisora-android-test-results`, 251,285 bytes, GitHub digest `sha256:381af36cfacf854b876781b57659eb4547a4f92cf8381f3ca2dbe41f231e599a`. Downloaded archive SHA-256 matched the GitHub digest; `unzip -t` reported no errors.
  - Milestone APK job `163852108734` was skipped; this run produced no APK. Do not treat the previous integration APK as including the vertical CJK changes.

### Latest verified privacy and rendering review
- The six-file source diff from `846b9df97e07f821530ff39cc6a1febe4da33575` to `203fc8e88210619e1c394c503151a78994340719` changes only the overlay/studio text-layout renderers, a pure layout helper, the studio fit policy, and tests.
- No screenshot upload, OCR-content persistence, translation history, page-data cache, provider behavior, or new network path was added. Offline OCR/translation remains on-device; online OCR text remains gated by explicit session approval.
- The existing background restoration implementation remains conservative perimeter-fit linear gradients; uncertain/high-frequency texture remains transparent fallback. It is not texture-aware inpainting.

### Next action — milestone APK
- Create a single documentation checkpoint commit with the `[build-apk]` marker to trigger the milestone pipeline from this verified source state.
- Wait for fast validation, Android 16 instrumentation, ARM64 phone APK assembly, disposable CI signing preflight, ABI/size/checksum validation, and artifact upload. Download the artifact, verify ZIP digest and APK SHA-256, inspect APK ZIP integrity and included native ABI before recording or sharing it.
- Any APK produced by CI's disposable signing preflight is a debug/test candidate, not a production-signed release.
- Physical-device validation remains a user-only gate: install and exercise the APK on Android 13–16 hardware, including system Stop/lock/unlock/rotation, OCR and text placement on representative comics, OEM display-capture behavior, IME/insets, TalkBack, low-end latency/memory/battery, and tablet/foldable layout.
- Other release work remains open: true texture-aware inpainting, mixed-script vertical orientation/kinsoku, dedicated reader UX, production signing, and physical-device regression evidence.


## ARISE execution — mixed-script vertical typography verified; APK checkpoint queued (2027-01-01)

### Exact branch state
- Repository: `kage049754/Webtoon-Translator`.
- Branch: `improve/irisora-overlay-polish`.
- Verified source HEAD: `2b29fc8e96cc92dc4c8c81855d7f28328315ee0e`.
- Workflow #1248 / run ID `52929200386`: terminal success on the exact source head. Workflow URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/52929200386.

### Mixed-script vertical orientation
- Commit `8fd5106db488df7ac0ba6ed3d68f784fbe8b6c30` introduced UAX #50 orientation grouping and Android ICU resolution.
- Commit `2b29fc8e96cc92dc4c8c81855d7f28328315ee0e` fixed the compiler issues, preserved spaces inside sideways Latin runs, and added regression coverage.
- Floating overlay and Image Translation Studio now group adjacent rotated Latin/digit graphemes into sideways runs, keep Han/Kana/Hangul and upright punctuation vertical, and pack complete runs into top-to-bottom, right-to-left columns. API 29+ uses Android ICU `Vertical_Orientation`; API 24–28 use a local conservative fallback.
- The source diff is restricted to vertical orientation/layout policies, the floating overlay and studio renderers, and related unit/instrumentation tests. No page-data storage, logging, provider, upload, screenshot, or network behavior changed.

### CI evidence — workflow #1248 / run ID `52929200386`
- Fast validation job `163867600270`: success. `testDebugUnitTest` completed successfully; retry-helper self-test passed.
- Zero-retention guard: passed; 67 production Kotlin files and 21 reviewed settings keys scanned. No prohibited page-content persistence/logging APIs found.
- Android 16 instrumentation job `163868541299`: success. JUnit XML suite reports 47 tests, 0 failures, 0 errors, 0 skipped. Both ICU orientation tests passed.
- Test artifact `18315630941`, `irisora-android-test-results`, 265,626 bytes; GitHub digest `sha256:a1fb17f4cf10eee3af2c7f6eeb69a4bdc76b66d7b6043319da28feefa32c22b3`. Downloaded archive SHA-256 matches the GitHub digest; `unzip -t` passed.
- Milestone APK job `163871770613`: skipped because the code commit did not contain `[build-apk]`. No APK from #1248.
- Previous APK run #1246 / artifact `18313517391` is from code head `d71f03045a248268a7a0fbce3f70503b1c2706d9`, before mixed-script orientation. It is not the current build.

### Earlier APK evidence — run #1246 (not current after the orientation change)
- Artifact ZIP size 17,909,219 bytes; GitHub and downloaded ZIP SHA-256 `1946a5660b2fa864d037df9a3bddd0fa75d01d8a12827fb439d05233da0cd043`.
- Contained `app-phone.apk`, 34,801,399 bytes; APK SHA-256 from the CI job log `383ac59a0600a575ee2c900f9f0f8724df4b58159c550139570506c73aa14b6a`.
- CI verified the phone artifact contains only `arm64-v8a` native libraries. The separately built 34 MiB disposable signed release APK passed v2 signature preflight, but its CI-only key was deleted; it is not a production-signed release.
- Downloaded ZIP digest matched GitHub; `unzip -t` passed.

### Next action
- This documentation checkpoint commit will include `[build-apk]` to trigger a fresh milestone build for `2b29fc8e96cc92dc4c8c81855d7f28328315ee0e`.
- Wait for fast validation, Android 16 instrumentation, optimized ARM64 phone APK assembly, signing preflight, size/ABI/checksum checks, and artifact upload. Download and verify the exact APK artifact before declaring it current.
- Continue with Japanese kinsoku line breaking and vertical punctuation after this milestone. Preserve grapheme clusters and word-level rotated runs.
- Remaining independent gates: API 24–28 fallback on physical hardware; real comic/page visual checks; Japanese kinsoku and transformed punctuation; texture-aware inpainting; physical MediaProjection/OEM/IME/TalkBack/memory/battery tests; production signing.


## ARISE recovery — Japanese kinsoku preview regression (2027-01-01)
- Current integration branch at inspection: `improve/irisora-overlay-polish`, HEAD `ac4bfa4b826f3abade6d87153c3928a25ef7fa04`.
- Latest milestone workflow #1250 / run ID `53026368198` on exact HEAD `ac4bfa4b826f3abade6d87153c3928a25ef7fa04` failed. Fast validation job `164191755000` passed unit tests and zero-retention source guard. Android 16 job `164192842150` failed one instrumentation test: `JapaneseKinsokuStudioInstrumentationTest.horizontalStudioPreviewUsesJapaneseStrictKinsokuBoundaries`; assertion output: `A line cannot start with a kinsoku-prohibited character: ゅょ」`. 49/50 emulator tests completed; one failed. Milestone APK job `164195571758` was skipped. No APK was produced.
- Test artifact `18354099209`, size 254,131 bytes, GitHub SHA-256 `731d97537d915e96c5f223a1ff8a9748d524f19d353df9a60efbf6a72c68a32d`, expires 2027-01-14. This artifact contains test reports only; no local download/checksum verification is claimed.
- Root cause: Studio's horizontal Compose preview relied on strict paragraph line breaking and only reduced font size for visual overflow. The platform layout could still split a kinsoku-prohibited small-kana suffix without reporting visual overflow. The preview therefore displayed invalid Japanese line boundaries even though the pure overlay wrapping policy guarded its own manual breaks.
- Fix batch prepared in this commit: add pure line-level violation detection; make Studio's actual TextLayoutResult callback shrink by 0.5sp (to the existing 4.5sp floor) whenever either visual overflow or a kinsoku violation occurs; add unit coverage and a narrow-width Compose instrumentation regression that exercises the adaptive re-layout path.
- Privacy/security review: changes are limited to in-memory rendering/layout and tests. No capture, OCR, translation, provider, persistence, logging, or network path changes.
- Next action: inspect the new push workflow, require unit tests + zero-retention guard + Android 16 instrumentation to pass, diagnose logs and correct any remaining failure. After green, trigger a fresh milestone APK and verify the downloaded artifact/checksum before recording it as current. Physical-device validation and production signing remain open.


- Pre-build source review caught and corrected a missing `KinsokuLineBreakPolicy` import in the Studio package before CI. This correction is included in the milestone commit below; no unverified compile result is claimed for the preceding source commit.
- Milestone trigger: current source + import correction + checkpoint are grouped under commit message `chore: verify Japanese kinsoku preview fix [build-apk]`. Expected checks: JVM unit suite, zero-retention guard, Android 16 instrumentation (including the narrow preview regression), then ARM64 APK assembly and artifact verification.


## ARISE execution — Japanese kinsoku fix and verified ARM64 APK (2027-01-01)

### Exact source and workflow
- Repository: `kage049754/Webtoon-Translator`.
- Branch: `improve/irisora-overlay-polish`.
- Source HEAD: `19f5410dd0b4e68c590d525b9d3aa675649c9c62`.
- Workflow #1252 / run ID `53059926980`: terminal success on the exact source HEAD. URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/53059926980.
- Fast validation job `164513511017`: JVM unit tests passed; zero-retention source guard passed across 68 production Kotlin files and 21 reviewed settings keys.
- Android 16 emulator job `164513510016`: passed. Downloaded test-results ZIP SHA-256 matched GitHub digest `9607a4db987db2418f6417b24dd3fd28c6c02ebacd35c6999ff684d5de01d907`; ZIP integrity passed. JUnit XML reports 50 tests, 0 failures, 0 errors, 0 skipped. Includes the horizontal Japanese Studio kinsoku regression, overlay kinsoku boundary tests, multilingual OCR and language-identification fixtures.
- Milestone APK job `164515406929`: passed all steps, including debug APK assembly, optimized ARM64 phone APK assembly, disposable signed release preflight, v2 signature verification, ARM64-only ABI checks, APK size/checksum checks, keystore deletion, and artifact upload.

### Downloaded APK verification
- Artifact: `irisora-phone-arm64-apk`, ID `18397146045`, 17,913,799 bytes; expires 2027-01-15.
- GitHub artifact ZIP digest: `sha256:46da6b94fd826887a4f54ed0363e8a5e614d67720a6c03e1b86f22d54b2ad71c`.
- Downloaded artifact ZIP SHA-256 matched exactly; `unzip -t` passed.
- APK entry: `app-phone.apk`, 34,801,399 bytes (33.19 MiB). Independent APK SHA-256: `ff52ddc7b0ccc779478ee3e5f8e66e03fd2d9ae77cd5f9b13a30469634722ec2`.
- Independent APK ZIP integrity passed; native library inventory contains only `arm64-v8a` (4 native libraries).
- Downloaded test APK is a CI test build, not a production-signed release. The separately generated release-preflight APK passed APK Signature Scheme v2 with a disposable CI key; the key was removed. Production signing remains unconfigured/unverified.
- APK download: https://github.com/kage049754/Webtoon-Translator/actions/runs/53059926980/artifacts/18397146045.

### Build observations and outstanding verification
- Release R8 emitted repeated Kotlin metadata parsing warnings while building with AGP 8.9.1 and Kotlin 2.2.21. The build and signature/ABI checks passed, but warning compatibility should be investigated before the next production release; do not suppress the warning without evidence.
- Physical-device installation and Android 13–16 MediaProjection Stop/lock/unlock/rotation/OEM lifecycle tests remain unverified. Emulator tests do not substitute for this matrix.
- The disposable CI signing key is not the user's production signing identity. Do not publish this test artifact as a Play Store release.

### Next execution
- Resume Phase 1 MediaProjection/foreground-service lifecycle audit from the actual code at this HEAD. Inspect `OverlayService.kt`, `ScreenCaptureManager.kt`, ML Kit cancellation/resource-retainer code and current tests. Add only evidence-backed lifecycle fixes/tests; preserve session-only data and per-session online consent.
- Continue after the lifecycle batch with OCR/performance profiling, texture-aware artwork restoration, dedicated reader UX, accessibility/adaptive layouts, full zero-retention runtime audit, production signing setup, and device-only verification gates. The roadmap remains incomplete.


## ARISE execution — UAX #50 transformed glyph rendering and verified ARM64 APK (2027-01-01)

### Exact source and workflow
- Repository: `kage049754/Webtoon-Translator`.
- Branch: `improve/irisora-overlay-polish`.
- Source HEAD: `16e310e71a88d9abd03ad33d47c96628b9d4e788`.
- Workflow #1260 / run ID `53135491753`: terminal success on the exact source HEAD. URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/53135491753.
- Fast validation job `164541267572`: JVM unit tests passed; zero-retention source guard passed across 68 production Kotlin files and 21 reviewed settings keys.
- Android 16 emulator job `164541898825`: passed. JUnit XML reports 51 tests, 0 failures, 0 errors, 0 skipped. New test `VerticalTextOrientationInstrumentationTest.androidIcuAppliesVerticalPresentationFormsToJapanesePunctuation` passed, alongside Japanese kinsoku, OCR, adaptive layout, importer and accessibility tests.
- Test report artifact `18400632002`, 262,268 bytes; GitHub digest and downloaded ZIP SHA-256 both `9a72d97679074b3a6c06433f3a9285a882197344cbfd1fe10ef75b7f4e96814a`; ZIP integrity passed.

### Implementation verified
- `VerticalTextRun` keeps source text separate from `renderText`, preserving original characters for kinsoku and semantic reading order.
- Supported UAX #50 Tu/Tr punctuation is mapped to vertical presentation forms in both the floating overlay and Image Translation Studio. Mapped Tr glyphs are rendered upright; unsupported Tr glyphs retain the rotated fallback; ordinary R Latin/digit runs remain grouped and rotated.
- Regression tests cover fullwidth transformed punctuation, Japanese vertical corner brackets, preserving source text, and distinguishing mapped vertical glyphs from rotated fallback.
- The Android 16 instrumentation test verifies ICU's actual classifications and presentation-form mapping. Android 7–9 fallback classification and physical-page screenshot verification remain unfinished.

### APK build and independent verification
- Milestone APK job `164544044775`: passed debug assembly, optimized ARM64 phone APK assembly, disposable CI signing preflight, v2 signature verification, ARM64 ABI verification, APK size/checksum validation, keystore removal, and artifact upload.
- Artifact `irisora-phone-arm64-apk`, ID `18400383281`, 17,914,171 bytes; GitHub digest `sha256:f574077deb198a72ee5792fd122f08b0fcc912d0fdd71b690a62e76005b5918c`.
- Downloaded artifact ZIP SHA-256 matched GitHub exactly; `unzip -t` passed.
- APK `app-phone.apk`: 34,801,399 bytes (33.19 MiB); independent SHA-256 `5d702ba0ca4b86c61d47c7294717432cd20d562facf80e4916be2b4d9225ae19`; APK ZIP integrity passed.
- Native libraries: 4 entries, all `arm64-v8a`. No other ABI present.
- Disposable release-preflight APK passed APK Signature Scheme v2; disposable CI key was removed. Downloaded `app-phone.apk` is a test build, not a production-signed release. Production signing and physical-device install remain open.
- APK download: https://github.com/kage049754/Webtoon-Translator/actions/runs/53135491753/artifacts/18400383281.

### Failure and correction
- Workflow #1259 / run `53134580661` failed Android instrumentation compilation because the new ICU test used `assertTrue` without importing it. The actual log reported the unresolved reference; the import was added in commit `16e310e71a88d9abd03ad33d47c96628b9d4e788`. The corrected exact-head workflow #1260 passed.

### Remaining build/release warning
- Both optimized phone and disposable release R8 minification emit repeated Kotlin metadata parsing warnings with AGP 8.9.1 and Kotlin 2.2.21. APK build and v2 signature preflight pass, but toolchain/R8 compatibility should be resolved before production release. Do not suppress the warning without evidence.

### Next execution
- Fix and test Android 7–9 UAX #50 fallback classification: classify known Tu/Tr punctuation before generic script/range upright defaults, and verify mapped-vs-rotated fallback behavior with JVM tests.
- Continue the remaining roadmap: MediaProjection physical-device lifecycle, texture-aware inpainting, reader UX, OCR/performance profiling, accessibility/adaptive layout, production signing, and real-device verification. The roadmap remains incomplete.


## ARISE execution — Android 7–9 vertical-orientation fallback coverage (2027-01-01)

### Exact source and CI evidence
- Repository: `kage049754/Webtoon-Translator`.
- Branch: `improve/irisora-overlay-polish`.
- Source HEAD: `fcd23da1273dbb5973f044e11b45aba51821a47f`.
- Workflow #1261 / run ID `53137569241`: both required validation jobs completed successfully on the exact source HEAD. The milestone APK job was skipped because this code commit did not contain the `[build-apk]` marker; the next documentation checkpoint will trigger a fresh APK build for this source.
- Fast validation job `164547884446`: JVM unit suite passed; zero-retention guard passed.
- Android 16 emulator job `164548717768`: passed. Downloaded JUnit XML reports 51 tests, 0 failures, 0 errors, 0 skipped. Artifact `18400949533`, 250,537 bytes; GitHub digest and downloaded ZIP SHA-256 both `209fde4e02aba0065539c78b9d6f70710a796d15feaa4a681bbee3c1d0109f0e`; archive integrity passed.

### Implementation
- Legacy Android 7–9 fallback now classifies known UAX #50 transformed-upright and transformed-rotated characters before generic script defaults. This includes CJK punctuation, fullwidth forms, quote/bracket classes, and the prolonged Katakana sound mark U+30FC.
- Common supported characters map to vertical presentation forms; unsupported Tr characters retain the rotated fallback. Original text remains unchanged for kinsoku and semantic reading order.
- The transformed-rotated lookup set is initialized once, not allocated for every code point.
- New JVM tests cover Tu/Tr classification, upright Han/Kana versus rotated Latin, emoji handling, and mapped versus unmapped fallback rendering.
- Android 16 CI verifies the ICU path. The deterministic JVM tests verify the legacy fallback policy, but no Android 7–9 physical device is available in CI; real API 24–28 behavior remains an explicit device-validation gate.

### Next action
- Trigger and verify a fresh ARM64 phone APK for the exact source HEAD `fcd23da1273dbb5973f044e11b45aba51821a47f`.
- Continue with MediaProjection lifecycle on physical devices, texture-aware artwork restoration, reader UX, OCR/performance profiling, adaptive/accessibility checks, production signing, and remaining release verification. The roadmap is not complete.


## ARISE execution — legacy vertical fallback APK verified (2027-01-01)

### Exact source and CI
- Source HEAD: `bc08a27444a6bfff60a2a184c42e9e0cb4ccdd4b` on `improve/irisora-overlay-polish`.
- Workflow #1263 / run ID `53138578306`: terminal success on the exact source HEAD. URL: https://github.com/kage049754/Webtoon-Translator/actions/runs/53138578306.
- Fast validation job `164550966083`: JVM unit tests passed; zero-retention guard passed.
- Android 16 emulator job `164551674617`: passed. JUnit XML reports 51 tests, 0 failures, 0 errors, 0 skipped. Test report artifact `18401996547`, 250,637 bytes; downloaded ZIP SHA-256 matched GitHub digest `ef65c3c17f2fb8a8d1d8cfffc69f9ffeb7659a958191e07670b90670b342e4d1`; ZIP integrity passed.

### Fresh ARM64 phone APK
- Milestone APK job `164554006006`: terminal success. Debug and optimized ARM64 phone assembly passed; disposable release preflight built and verified with APK Signature Scheme v2; native ABI and checksum validation passed; disposable keystore removed; optimized phone APK uploaded.
- Artifact `irisora-phone-arm64-apk`, ID `18400584743`, 17,913,870 bytes; GitHub and downloaded archive SHA-256 `52f7b50ad2cbf4398e74e3b0e41ac13895fa2a763422f106a66493bd17032964`.
- Downloaded artifact ZIP passed `unzip -t`. APK `app-phone.apk`: 34,801,399 bytes (33.19 MiB), SHA-256 `def864e78eea4e5f3f89483c3984aaba6d2b69ae24b5de1823142309c8540066`; APK ZIP integrity passed.
- Four native library entries; all are `arm64-v8a`. No other ABI present.
- The downloaded phone APK is an optimized test build, not a production-signed release. The separate disposable release-preflight APK passed v2 signature verification; its key was removed. Production signing and physical-device install remain open.
- APK artifact: https://github.com/kage049754/Webtoon-Translator/actions/runs/53138578306/artifacts/18400584743.

### Known warning and remaining gates
- R8 continues to emit Kotlin metadata parsing warnings during both phone and release minification with AGP 8.9.1 and Kotlin 2.2.21. Builds still succeed, but resolve toolchain compatibility before production release.
- Android 7–9 fallback behavior is covered by deterministic JVM tests, not by a physical Android 7–9 device. Physical Android 7–9 and Android 13–16 lifecycle, OEM capture, visual page, accessibility, memory and battery validation remain open.
- Next engineering work: continue MediaProjection lifecycle hardening where code-level gaps are found; then texture-aware restoration, reader UX, OCR/performance profiling, toolchain/R8 compatibility and production signing. The full roadmap remains incomplete.


## ARISE execution — branch-head recovery, artifact verification, and MediaProjection audit (2027-01-02)

### Current repository state
- Integration branch: `improve/irisora-overlay-polish`.
- Verified branch HEAD: `af2fbce6360b7839a7e8dddec3a7179d714069ce`.
- This HEAD is a documentation-only checkpoint after code commit `bc08a27444a6bfff60a2a184c42e9e0cb4ccdd4b`; no application source changes were introduced by the checkpoint.
- Three open pull requests were found (#89 branding, #88 foundation/Godhood upgrade, and #1 initial IRISORA foundation). They require separate review/triage; no merge or closure was performed in this pass.

### Latest branch-head CI
- Workflow #1264 / run ID `53140585222`: terminal success on exact branch HEAD `af2fbce6360b7839a7e8dddec3a7179d714069ce`.
- Fast validation job `164557203745`: passed.
- Android 16 emulator job `164557823908`: passed.
- Milestone APK job `164560213296`: skipped by workflow configuration because this documentation checkpoint did not include the `[build-apk]` trigger. This is not an APK build pass.
- Android test report artifact `18401593940`, GitHub digest `sha256:80511dc7a026ae3d2e1c6969afe2e245289cfd6504429c5abfabe75cc60389dd`. Downloaded ZIP SHA-256 matched; `unzip -t` passed. JUnit XML: 51 tests, 0 failures, 0 errors, 0 skipped.

### Latest verified ARM64 APK
- Source code commit: `bc08a27444a6bfff60a2a184c42e9e0cb4ccdd4b` (parent code state of the current docs-only HEAD).
- Workflow #1263 / run ID `53138578306`, milestone APK job `164554006006`: terminal success; debug and optimized ARM64 builds, disposable release-signing preflight, APK v2 signature verification, ABI/size/checksum checks, key removal and artifact upload passed.
- Artifact `irisora-phone-arm64-apk`, ID `18400584743`, 17,913,870 bytes; GitHub and downloaded ZIP SHA-256 `52f7b50ad2cbf4398e74e3b0e41ac13895fa2a763422f106a66493bd17032964`; ZIP integrity passed.
- Extracted `app-phone.apk`: 34,801,399 bytes (33.19 MiB); SHA-256 `def864e78eea4e5f3f89483c3984aaba6d2b69ae24b5de1823142309c8540066`; APK ZIP integrity passed; four native library entries, all `arm64-v8a`.
- This is an optimized test APK, not production-signed. No physical-device installation is claimed.

### MediaProjection code audit (no unverified completion claim)
- Reviewed `OverlayService.kt`, `ScreenCaptureManager.kt`, `ProjectionSessionTeardownPolicy.kt`, `InFlightResourceRetainer.kt`, and the teardown policy tests at the current branch HEAD.
- Confirmed callback registration precedes the single `createVirtualDisplay` call, in line with Android's API 34+ single-use projection token rules. Configuration changes resize the existing virtual display and replace its surface rather than creating a second virtual display. System `onStop` cancels session work before capture teardown; teardown actions are best-effort and idempotent. Capture readers are retired only after in-flight image leases release them.
- No source change was made from this audit because no deterministic code defect was established from the inspected implementation. Physical Android 13–16 status-bar Stop, lock/unlock, competing projection, process-death, OEM behavior, and API 24–28 fallback remain unverified device gates.
- Android reference reviewed: https://developer.android.com/about/versions/14/behavior-changes-14 and https://developer.android.com/media/grow/media-projection (single-use projection, callback-before-create, resize/setSurface, and system-stop cleanup guidance).

### Next action
- Continue with texture-aware artwork restoration: inspect the current perimeter-gradient reconstruction and both renderers, define a conservative line-art-preserving fallback, add deterministic image/policy regression tests, then run fast validation and Android 16 instrumentation. Do not claim texture-aware inpainting until visual fixtures demonstrate preservation of nearby artwork and line edges.
- Keep production signing, R8/Kotlin metadata compatibility, physical-device MediaProjection matrix, real-page screenshot review, accessibility, memory/battery profiling, and tablet/foldable verification open. The roadmap remains incomplete.


## ARISE execution — conservative artwork-edge guard (2027-01-02)

- Starting source HEAD: `f4928b80336ee9ed6f140258c66aade29e43b297`.
- MediaProjection lifecycle code review completed without a deterministic source defect; system-stop callback ordering, one-use projection/virtual-display creation, reader leases, and idempotent teardown were checked. Physical-device system UI/OEM/process-death validation remains open.
- Implemented a conservative artwork-preservation guard in `BackgroundPatchPolicy`: patch confidence is now bounded by both mean gradient residual and worst per-sample RGB residual. This prevents one strong dark/light perimeter outlier (for example, a thin ink contour crossing the sampled ring) from being diluted by otherwise smooth samples and receiving an opaque replacement patch.
- Added `singleHighContrastLineArtEdgeForcesTransparentFallback` to `BackgroundPatchPolicyTest`; existing uniform fill, smooth horizontal/vertical gradients, uncertain fill, and 500 generated high-frequency texture cases remain in the suite.
- Source commits: `fa2fd4fd6368b8d0f8e87de0e8c36730b436154f` (policy) and `57fea2c9f222b03167e5cf8c6f0615ec64fcaaca` (regression test). Diff review: only `BackgroundPatchPolicy.kt` and its unit test changed; no storage, network, UI lifecycle, or dependency changes.
- Workflow #1265 / run `53225199513` was superseded and cancelled after the test commit was pushed; it is not a failure or pass. Workflow #1266 / run `53225247348` is queued for exact test commit `57fea2c9f222b03167e5cf8c6f0615ec64fcaaca`; fast-validation job `164825294346` is queued. Resume by polling this run, inspecting logs if it fails, and rerunning after a fix. No verification claim is made for this patch yet.
- This is a safer gradient-patch fallback, not texture-aware inpainting. Line-art and textured artwork restoration remain unfinished until a content-preserving inpainting implementation and real visual fixtures are verified.


## ARISE execution — latest artwork guard CI checkpoint (2027-01-02)

- Current branch HEAD before this checkpoint: `8db6037be6fe0e8cc7b7e11a96abfc2254a6d88e`.
- Workflow #1268 / run ID `53225325069` targeted that exact HEAD. Its fast-validation job `164825490553` reached the JVM `Run unit tests` step; setup and transient dependency retry helper passed. The job remained in progress at the last poll, so no unit-test or zero-retention result was available yet.
- Earlier workflow #1267 / run `53225247348` and documentation-only workflow #1266 / run `53225199513` were cancelled by newer branch pushes; they are superseded, not failed test runs.
- The current status checkpoint is a documentation-only commit. If it supersedes #1268, resume by polling the newest run for this branch and require the full fast-validation result before marking the edge guard verified. If it fails, fetch the exact job log, correct the cause, and rerun.
- Code under test remains commits `fa2fd4fd6368b8d0f8e87de0e8c36730b436154f` and `57fea2c9f222b03167e5cf8c6f0615ec64fcaaca`; the added guard is not yet CI-verified.


## ARISE verified — adaptive artwork-edge sampling (2027-01-02)

- Integration branch: `improve/irisora-overlay-polish`; source HEAD: `b532e56f893f458185ce868192ea1d5e7bf92988`.
- Commit `b532e56f893f458185ce868192ea1d5e7bf92988` replaces the five-sample-per-edge perimeter scan in `TranslationOverlayView.sampleBackground` with adaptive sampling at approximately four-pixel intervals, bounded to 4–128 steps per axis. The maximum number of perimeter samples is bounded; gradient fitting, confidence thresholds, overlay rendering, and Image Translation Studio rendering remain otherwise unchanged.
- New Android 16 bitmap instrumentation: `TranslationOverlayBackgroundSamplingInstrumentationTest.detectsSinglePixelInkBetweenLegacyPerimeterSamplePositions` proves a single dark contour between legacy sample points forces transparent fallback; `denseSamplingKeepsSmoothBackgroundGradientEligible` proves smooth gradients remain eligible. Both pass.
- Workflow #1271 / run ID `53262278899` completed successfully on the exact source HEAD: https://github.com/kage049754/Webtoon-Translator/actions/runs/53262278899.
  - Fast validation job `164943804583`: success; Gradle unit tests and zero-retention guard passed.
  - Zero-retention guard: 68 production Kotlin files scanned, 21 reviewed settings keys; no prohibited page-content persistence or logging APIs detected.
  - Android 16 instrumentation job `164944432968`: success; JUnit XML reports 53 tests, 0 failures, 0 errors, 0 skipped.
  - Test artifact `18451516372`, `irisora-android-test-results`, 247,511 bytes; GitHub SHA-256 `769c382d547ff93e4475701e26fe63c6cd67037c907a229caefab28c5c8b9bb8`. Downloaded archive SHA-256 matched the GitHub digest; `unzip -t` passed. Test report includes both new edge-sampling cases.
  - Milestone APK job `164946212228` was skipped by design because this test-only commit did not include `[build-apk]`; no APK from #1271 is claimed.
- This change improves the conservatism of gradient reconstruction; it does not implement texture-aware inpainting. A later restoration algorithm still needs visual-quality fixtures and line-art-preservation evidence. No real-comic screenshot or physical-device result is claimed.
- Next engineering batch: update AGP to a Kotlin-2.2-compatible R8 release and modernize deprecated Node-20 GitHub Actions to their Node-24 versions. Verify a minified ARM64 milestone APK and inspect the R8 log for disappearance of the Kotlin metadata parsing warnings before marking that toolchain warning resolved.


## ARISE execution — R8 compatibility and Node 24 workflow migration (2027-01-02)

- Starting docs/source HEAD: `4613a82dc799d5b9831ec8daea0213cc0adf2a5f` (documentation checkpoint at `4613a82dc799d5b9831ec8daea0213cc0adf2a5f`).
- Investigated previous minified ARM64 and disposable release build logs: both built successfully, but R8 repeatedly warned that it could not parse Kotlin metadata with AGP 8.9.1 and Kotlin 2.2.21. This warning is not being suppressed.
- Compatibility research: Android's Kotlin/R8 matrix requires AGP in the 8.10 line and bundled R8 at least 8.10.21 for Kotlin 2.2; AGP 8.10.1 bundles R8 8.10.24. AGP 8.10 supports API 36, Gradle 8.11.1 and JDK 17, so the existing Gradle/JDK settings remain unchanged. References: https://developer.android.com/build/kotlin-support and https://developer.android.com/build/releases/agp-8-10-0-release-notes.
- Implementation batch (verification pending): root plugin version AGP 8.9.1 → 8.10.1; retain Kotlin Android/Compose plugin 2.2.21 and Gradle 8.11.1. Update `gradle/actions/setup-gradle` from v4 to v6 and `actions/upload-artifact` from v4 to v7 in both build and release workflows, moving those steps to Node 24. Upload Artifact v6 requires Actions runner 2.327.1 or newer; workflows use GitHub-hosted Ubuntu runners. References: https://docs.gradle.org/current/userguide/github-actions.html and https://github.com/actions/upload-artifact/releases/tag/v6.0.0.
- Required validation: branch-head push workflow plus milestone APK job. Inspect R8 output for the former Kotlin metadata warning; verify optimized ARM64 APK, disposable signed release APK v2 signature and cleanup, artifact ZIP and APK SHA-256, ABI and archive integrity. Do not mark compatibility resolved until these checks complete.
- No production signing secret is added or changed. Physical-device testing and stable production signing remain outstanding.


## ARISE action-runtime follow-up — upload-artifact v7 (2027-01-02)

- Follow-up prepared on source parent `81f5db36cd62c7a1c4b75dfee8a3934cd40bc880`; pending push until workflow #1273 completes to avoid cancelling its milestone build.
- Update both build and release workflows from `actions/upload-artifact@v6` to `@v7`. The current v7.0.2 release was checked: its action manifest declares `runs.using: node24`; release notes add HTTP 429 retry handling and `@actions/artifact` 6.3.1. Existing inputs/outputs used by IRISORA remain present (name, path, if-no-files-found, retention-days, artifact-id and artifact-digest).
- Sources: https://github.com/actions/upload-artifact/releases (v7.0.2) and https://raw.githubusercontent.com/actions/upload-artifact/v7/action.yml (Node 24 manifest and compatible inputs/outputs).
- CI must validate this version in the next build workflow before the migration checklist can be marked complete.


## ARISE verified — AGP/R8 compatibility and ARM64 milestone APK (2027-01-02)

- Source HEAD: `81f5db36cd62c7a1c4b75dfee8a3934cd40bc880` on `improve/irisora-overlay-polish`.
- Workflow #1273 / run ID `53263260337` completed successfully on that exact HEAD: https://github.com/kage049754/Webtoon-Translator/actions/runs/53263260337.
  - Fast validation job `164946952584`: passed, including JVM unit tests and zero-retention source guard.
  - Android 16 emulator job `164947629670`: passed; JUnit XML from artifact `18451218357` reports 53 tests, 0 failures, 0 errors, 0 skipped. The downloaded ZIP SHA-256 matched GitHub digest `737e9c95cd666273f63a2330dad1f7ab0a8f639e63a4b0beea379e276688cdbd`; `unzip -t` passed.
  - Milestone APK job `164949590709`: passed all steps. Debug build, optimized phone APK build, disposable CI signing key creation, signed release build, v2 signature/ARM64 validation, disposable keystore cleanup, optimized phone APK checksum/size/ABI check, and artifact upload succeeded.
- R8 verification from the actual 52,858-character milestone job log:
  - `minifyPhoneWithR8` and `minifyReleaseWithR8` both executed; all three Gradle build commands ended `BUILD SUCCESSFUL`.
  - Exact counts for `WARNING: R8:`, `error occurred when parsing kotlin metadata`, `Could not parse kotlin metadata`, and `Kotlin metadata parsing`: zero. The prior AGP 8.9.1/Kotlin 2.2 warnings are therefore resolved for the current toolchain.
  - The temporary release APK passed APK Signature Scheme v2. CI certificate SHA-256: `04a7e6ae1c6fa0f31208f5e868cd915cec1ffdc672d8ef063fa4ab40cdb7b33b`. The disposable validation keystore removal step passed. This is not the stable production certificate.
- Current optimized ARM64 phone artifact: `irisora-phone-arm64-apk`, ID `18452505762`, 17,916,316-byte ZIP; GitHub SHA-256 `531780b2f0b8fe42a6173d8feb6e97a62e2ffc62039572d9ea18fb7bd6d572f8`.
  - Downloaded ZIP SHA-256 matched GitHub; `unzip -t` passed.
  - Extracted `app-phone.apk`: 34,801,399 bytes (33.19 MiB), SHA-256 `6062bcbfe6d60902f29236abb6fbc22d8b21b435cbfb1bb2b8f654c57cd7c42d`; APK ZIP integrity passed.
  - Four native libraries are present, all under `arm64-v8a`; no other ABI is packaged.
  - Artifact link: https://github.com/kage049754/Webtoon-Translator/actions/runs/53263260337/artifacts/18452505762.
  - The downloaded phone APK is an optimized test APK. It is not a production-signed release; the separate disposable release variant was signed and verified using the temporary key.
- Toolchain source now also updates `actions/upload-artifact` to v7 in both build and release workflows. v7's checked manifest declares Node 24. Its own branch-head CI verification is pending in the next run; do not mark the full Node 24 migration complete until v7 is exercised by the workflow.
- Physical-device installation, OEM MediaProjection behavior, and production signing are still open.


## ARISE implementation checkpoint — complete monochrome theme palette (2027-01-02)

- Prepared batch parent: `9c08ba6cf55c7c538758e1d1fc13beb9be983063`; workflow #1274 / run `53265028057` is now terminal success on that exact source head. The palette change itself remains prepared and has not yet been pushed.
- Material Compose BOM `2024.06.00` resolves Material 3 `1.2.1`; the current API includes 36 color roles. Shared `irisoraColorScheme` now explicitly sets all 36 for light and dark modes, including seven surface roles (`surfaceBright`, `surfaceDim`, and five `surfaceContainer*` roles) omitted by the earlier draft.
- JVM tests enumerate all 36 properties and require equal RGB channels in both schemes. Android instrumentation checks native accent, error, activated-control, normal-control, and highlight colors resolve to neutral grayscale from the app theme.
- The app manifest applies `Theme.Irisora` to both application and launcher activity. Settings and online-consent dialogs explicitly use MaterialTheme surface/content colors; Studio's Compose surfaces and selection chips use MaterialTheme tokens. No persisted data or translation/provider paths are changed.
- Legacy `purple_primary` and `purple_dark` resources have no in-repository references in code search; their unused names are removed from `colors.xml`. The native theme accent and control attributes are explicitly grayscale.
- Required verification after push: JVM unit tests, zero-retention guard, and Android 16 instrumentation. The separate reader-navigation milestone will run the ARM64 APK gate against this palette as well; inspect UI screenshots or device rendering before considering all app surfaces visually complete. The source palette tests verify color values, not the final pixel output of every dialog.
- Research references: Compose BOM managed dependency mapping for `2024.06.00` lists Material 3 `1.2.1`; official ColorScheme API documents the additional surface roles as present since Material 3 `1.2.0`. https://mvnrepository.com/artifact/androidx.compose/compose-bom/2024.06.00/dependencies and https://developer.android.com/reference/kotlin/androidx/compose/material3/ColorScheme.


## ARISE verified — Node 24 actions, APK artifact and #1274 release preflight (2027-01-02)

- Source HEAD: `9c08ba6cf55c7c538758e1d1fc13beb9be983063`, branch `improve/irisora-overlay-polish`.
- Workflow #1274 / run `53265028057` terminal success: https://github.com/kage049754/Webtoon-Translator/actions/runs/53265028057.
  - Fast validation job `164952415417`: success (JVM unit tests and zero-retention guard).
  - Android 16 emulator job `164953124607`: success. Report artifact `18453295135`, 258,830 bytes, GitHub SHA-256 `fa6135af153a6749a9cf466969a274baf7c69833caa71077d457a2bbccef8c37`; downloaded ZIP digest matched and `unzip -t` passed. JUnit XML: 53 tests, 0 failures, 0 errors, 0 skipped.
  - Milestone APK job `164955151028`: success on all steps: debug APK, optimized ARM64 phone build, disposable CI signing key creation, minified release build, signature/ABI validation, temporary keystore deletion, optimized APK size/checksum check, and v7 artifact upload.
- Node 24 action verification:
  - Inspected the checked action manifests: `actions/checkout@v5` declares Node 24; `actions/setup-java@v5` declares Node 24; the pinned `ReactiveCircus/android-emulator-runner` action declares Node 24; `actions/upload-artifact@v7` declares Node 24. `gradle/actions/setup-gradle@v6` is a composite action.
  - The workflow actually ran the v7 report upload and v7 optimized APK upload successfully, producing artifact IDs `18453295135` and `18452139506`. The signed-release workflow also references upload-artifact v7; its separate production-signing workflow path remains subject to the stable secret-backed release gate.
- R8/Kotlin 2.2 compatibility was rechecked in the 52,974-character milestone job log:
  - Both `minifyPhoneWithR8` and `minifyReleaseWithR8` executed; all three Gradle build commands completed successfully.
  - Counts for `WARNING: R8:`, `error occurred when parsing kotlin metadata`, `Could not parse kotlin metadata`, and `Kotlin metadata parsing`: zero.
  - Disposable release APK passed APK Signature Scheme v2. Temporary CI certificate SHA-256: `17307f10eb4934ee474adc73ff527c85d212cbe7a98c9fa864fc2b6e87307f7d`. Removal of the disposable keystore passed; this is not the production certificate.
- Optimized ARM64 phone artifact `irisora-phone-arm64-apk`, ID `18452139506`, ZIP size 17,916,328 bytes; GitHub SHA-256 `82588229db99a5332277c5ca5fa65b01dd99ea7b25e0614250dc1ec7f76d8493`.
  - Downloaded ZIP SHA-256 matched GitHub and `unzip -t` passed.
  - Extracted `app-phone.apk`: 34,801,399 bytes (33.19 MiB); SHA-256 `362b1aea5d74a5d9352b3b72ec8c36cf589e0295c31fccb1a6675c0aae220987`; APK ZIP integrity passed.
  - Four native libraries, all `arm64-v8a`; no other ABI present.
  - Artifact: https://github.com/kage049754/Webtoon-Translator/actions/runs/53265028057/artifacts/18452139506.
  - The optimized phone APK is a test build, not production signed. The separate temporary release variant passed v2 signing preflight.
- Package-size inspection of the APK found two large required native libraries (`libtranslate_jni.so` ~16.36 MB and `libmlkit_google_ocr_pipeline.so` ~11.06 MB). Some ML Kit OCR asset payloads are byte-identical under different model paths; no vendor asset was removed because model/resource path assumptions have not been verified. Keep size reduction evidence-based and preserve supported OCR scripts.
- Still open: stable production signing, physical-device installation, MediaProjection/OEM matrix, real comic page visual QA, low-end memory/battery profile, and tablet/foldable validation.


## ARISE failure diagnosis and correction — native theme instrumentation context (2027-01-02)

- Palette source commit `10989a811c017ebb744b388105e11b2988abc522` workflow #1275 / run `53267173967`:
  - Fast validation job `164959196768` passed; zero-retention source guard scanned 69 Kotlin files and 21 settings keys with no prohibited page-content persistence/logging APIs.
  - Android 16 job `164959756082` failed only the new `IrisoraNativeThemeColorInstrumentationTest`; JUnit XML from artifact `18453900314` reports 54 tests, 1 failure, 0 errors, 0 skipped. ZIP SHA-256 `2ea79fb34619691be6a387d0bbaefc54557b2eee17ac1a1f698ba5669e9f0dc9` matched GitHub and archive integrity passed.
- Exact failure: `android.R.attr.colorAccent` (`0x01010435`) resolved from `InstrumentationRegistry.targetContext` with unequal red/green channels (73 versus 93). The test used the instrumentation application context rather than the actual launcher Activity theme. This is a test-context defect; it does not establish that `Theme.Irisora` itself is tinted. The manifest applies `@style/Theme.Irisora` to both application and `MainActivity`, and that style explicitly sets `android:colorAccent` to `@color/accent` (#777777).
- Correction committed as `07c98c395807687d5739c13932c96f1d4a188b73`: assertions now launch `MainActivity` using `ActivityScenario` and obtain styled attributes from the actual Activity. All five native control/error colors are still checked; no app theme value was weakened or removed.
- Workflow #1276 / run `53268369159` passed the corrected check on API 36 (54 tests, 0 failures/errors/skips), so the Phase 0 Material 3 palette subtask is verified.


## ARISE verified — palette test correction (2027-01-02)

- Commit `07c98c395807687d5739c13932c96f1d4a188b73` corrected the #1275 instrumentation false failure by reading framework colors from the actual `MainActivity` theme rather than the instrumentation application context.
- Workflow #1276 / run `53268369159` completed successfully on exact source HEAD `07c98c395807687d5739c13932c96f1d4a188b73`: https://github.com/kage049754/Webtoon-Translator/actions/runs/53268369159.
  - Fast validation `164962987397`: passed JVM unit tests and zero-retention guard.
  - Android 16 job `164963623830`: passed; JUnit report contains 54 tests, 0 failures, 0 errors, 0 skipped. New native-color instrumentation passed for accent, error, activated control, normal control, and control highlight.
  - Android report artifact `18454370433`, 262,721 bytes; GitHub/downloaded ZIP SHA-256 `ab4bffe2bd8978cc4415a637ef1d92422020e6291bb826555bb1b6c7638584b0`; ZIP integrity passed.
  - Milestone APK job `164965502881` was skipped as expected for this test-only commit without `[build-apk]`. A fresh APK gate is triggered by the following reader feature commit.
- Phase 0's 36-role Material 3 palette subtask is marked complete. The overall monochrome brand task remains open pending visual screenshot review of launcher, dialogs, Studio and notifications on representative devices.

## ARISE implementation checkpoint — session-only SAF folder navigation (2027-01-02)

- Feature batch: SAF folder Previous/Next page navigation, prepared on parent `07c98c395807687d5739c13932c96f1d4a188b73`. This is the next code task in Phase 4.
- State: nullable active page index in the open Image Translation Studio only. It resets when the folder closes, a nested folder is opened, or a new SAF tree is chosen.
- Natural-order list: reuse the current bounded (500 child items) SAF importer result. Directory entries remain browsable but are excluded from page numbers; file image order is not re-sorted in the navigation policy.
- Controls: Previous, page count and Next are shown immediately above the preview (not beneath the expandable folder list). They disable while a decode is active and at either boundary; no wrap.
- Decode and memory ownership: both initial folder-page opens and subsequent navigation use the existing URI builder and one-page ImageSessionImporter decoder with pending-bitmap registration/acceptance. The previous preview stays leased during replacement decoding, so the transition can briefly hold two page bitmaps; after acceptance the prior page is retired. No multi-page cache/list is introduced.
- Privacy: no persistable URI permission, page copy, archive extraction, disk cache, history, translation persistence, or export is added.
- JVM policy tests cover directory filtering plus natural-order preservation, previous/next movement, boundaries, and invalid inputs. Verification pending in the next CI: fast tests, zero-retention guard, Android 16 instrumentation, optimized arm64 APK and signed preflight.
- Physical DocumentsUI/OEM/cloud-provider and real-device navigation remain unverified.
