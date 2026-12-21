# IRISORA Implementation Status

Last updated: 2026-12-21

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active development branch: `improve/irisora-overlay-polish`; focused changes are validated on PR branches before merge.
- Latest merged implementation commits: `81cac12d41504d80b371a382664fb995f5e4776f` (PR #27 resource lifecycle) and `9edcd24fa3601e46f1379fdce2db800b8e37d579` (PR #28 image studio). The current development line includes capture/ML Kit lifetime protection, Photo Picker image import, OCR-aligned session preview, and accessible zoom/pan controls.
- Latest governance documentation commits on this branch: `3f319716ab649a6632d913ecfaed686971379fc7` (ARISE), `7ed05561a8914f4c81618fc25396b964afc45195` (GODHOOD), and `ee0e53eb758e44da6165e7b89ea9a2a8c17755ad` (ROADMAP).
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Implemented user-facing capability: floating MediaProjection overlay, scan-area selection, offline translation, optional MyMemory/Gemini online providers, secure Gemini key storage, overlay typography/background settings, and a single-image in-memory translation studio with OCR-positioned preview overlays.
- The image translation studio is implemented through PR #28; crop and manual OCR correction are in open PRs #29 and #30. The built-in reader and ephemeral batch workflows remain roadmap items.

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

### Image Translation Studio foundation (PR #28, merged)

- PR: https://github.com/kage049754/Webtoon-Translator/pull/28
- Merge commit: `9edcd24fa3601e46f1379fdce2db800b8e37d579`.
- Validation: run #483 / ID `50704296474` passed `testDebugUnitTest`, Android instrumentation test compilation, and `scripts/verify_zero_retention.py`. The milestone APK job was skipped.
- Images enter through Android Photo Picker. Import validates image MIME type, applies EXIF orientation, decodes directly from the selected content URI, and bounds the preview allocation to a 4,096-pixel edge and 16-million-pixel maximum.
- The preview preserves image aspect ratio and renders translated text over each OCR region using source-image bounding boxes. Transformed preview gestures and the accessible Zoom in / Zoom out / Reset actions share a tested transform policy (scale bounded to 1×–4× with clamped pan).
- Source images, OCR text, and translated results are session-only. Bitmap ownership has separate session, Compose-render, and OCR leases; replacing/closing a page retires it and delays recycling until all leases release. The merged ML Kit task-draining lifecycle helper prevents cancellation of `Task.await()` from closing an SDK client or bitmap while the underlying native task still uses it.
- No image export, gallery save, history, persistent page cache, or page-content upload path was added.
- The instrumentation APK was compiled, not executed on an emulator or device. Photo Picker, crop gestures, preview rendering, OCR accuracy, low-memory behavior, and TalkBack remain to be tested on-device.
 
### Next Image Translation Studio work (open PRs)

- PR #29 (crop): https://github.com/kage049754/Webtoon-Translator/pull/29 — adds bounded drag selection and in-memory crop replacement. Equivalent feature branch run #489 / ID `50704726325` passed unit tests, instrumentation test compilation, and zero-retention guard. Exact clean-branch run #496 / ID `50704970300` remains in progress at the unit-test step; do not treat it as passed.
- PR #30 (OCR correction): https://github.com/kage049754/Webtoon-Translator/pull/30 — editable recognized text and per-bubble offline re-translation. Run #499 / ID `50705167330` passed all fast-validation gates. PR is stacked on PR #29 and is not merged.
- PR #31 (parallel bubble translation): https://github.com/kage049754/Webtoon-Translator/pull/31 — runs independent bubble translations concurrently while reusing the existing two-slot ML Kit concurrency gate and preserving OCR order. Run #502 / ID `50705592766` is in progress; no result is claimed.
- No new APK artifact was produced by these PR checks. The previous verified APK in this document predates PR #27 and PR #28.
- A fresh milestone APK build is being triggered from the current development head after PR #27 and PR #28. It includes the session-only image import/overlay preview and zoom/pan, but not the still-open crop, OCR-correction, or parallel-translation PRs.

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
