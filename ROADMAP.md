# IRISORA Roadmap

Status labels: **Verified**, **In progress**, **Planned**, **Blocked**. A feature is not Verified without evidence recorded in IMPLEMENTATION_STATUS.md.

## Phase 0 — Foundation and identity
- [x] Confirm product identity: IRISORA — Stories Beyond Language.
- [x] Define GODHOOD engineering constitution and ARISE execution protocol.
- [ ] Apply monochrome brand system consistently across launcher, app shell, dialogs, and notifications (launcher, in-app header, and notification status-bar icon use the monochrome mark; dialogs and remaining surfaces still need review).
  - [x] Centralize and test all 36 Material 3 1.2.1 color roles in light/dark modes and native Android control colors. `IrisoraColorSchemeTest` verifies all roles are grayscale in light/dark themes; `IrisoraNativeThemeColorInstrumentationTest` resolves the five native control/error roles through the actual `MainActivity` theme. Workflow #1276 / run `53268369159` passed 54 Android 16 tests (0 failures/errors/skips). Full surface screenshot review remains part of the broader brand audit.
- [x] Keep the launch screen focused on mode, performance, and primary actions; keep privacy, language coverage, and permission explanations in Settings/About. Preserve the explicit online consent prompt at the start of every online overlay session (PR #47; Android 14 UI tests passed).
- [x] Establish automated unit-test baseline and regression checks (54 JVM unit-test cases cover OCR sanitization, consent, reading order, recognizer selection, script detection, cancellation, resource cleanup, capture geometry, duplicate starts, and OCR concurrency; four Android instrumentation fixtures cover Spanish, Korean, Japanese, and Chinese OCR. An Android 14 emulator workflow now executes them; physical-device coverage remains outstanding; milestone APK production waits for fast validation and emulator tests).
- [x] Document architecture, data flows, permissions, and provider privacy (`ARCHITECTURE.md`; implementation facts reviewed against the manifest, activity, managers, and settings store).

## Phase 1 — Stabilize existing translator
- [ ] Audit MediaProjection and foreground-service lifecycle across Android versions (partial hardening merged and emulator-verified: capture initialization failure stops the service; capture/projection cleanup is idempotent; duplicate starts are rejected; foreground-promotion rejection now stops safely; Android 13+ notification permission is optional with a Settings opt-in; scan jobs are cancelled before SDK cleanup and on system projection stop; default-display and Android 14 captured-content resize events update the capture pipeline. Android 13–16 status-bar Stop, lock/unlock, OEM behavior, process-death and physical-device runtime matrix remain open).
  - [x] Keep Android 13+ notification permission optional for overlay startup. `POST_NOTIFICATIONS` is no longer requested during Start Overlay; the flow proceeds directly to MediaProjection consent, with a Settings link for deliberate opt-in. PR #86 merged as `9218d83bb0e85a56376d3da7c81330d4f5656609`; push #1147 and PR #1148 both passed 44 Android 16 instrumentation tests (0 failures/errors/skips), including `notificationsAreOptionalAndCanBeManagedFromSettings`. Physical Android 13+ notification drawer/Task Manager verification remains open.
  - [x] Handle `startForeground()` promotion failures as controlled startup failures: reset session-only online consent, stop the rejected start request, show a generic permission/platform message, and return `START_NOT_STICKY`. PR #85 merged as `0ef818bb274790febe2a8109c45adc5b8476860f`; push #1142 and PR #1143 both passed 43 Android 16 tests (0 failures/errors/skips), including three JVM policy tests. Device/OEM-specific rejection paths remain to be exercised on hardware.
- [ ] Audit OCR recognizer selection, concurrency, deduplication, reading order, and memory pressure. Reading-order, Fast-mode selection, script detection, two-request concurrency, lazy recognizer creation, and Fast-mode client retirement have JVM tests; emulator and physical-device performance profiling remain.
- [x] Add representative multilingual image-based OCR and language-identification regression fixtures (Android 14 coverage now includes Hindi/Devanagari OCR plus Spanish, Filipino, French, and Indonesian page-language identification alongside Japanese/Korean/Chinese OCR; PR #55 run #50903966335 passed 22/22 instrumentation tests; physical-device accuracy remains unverified).
- [ ] Improve cancellation, retry, timeout, and provider error handling (partial fixes merged in PRs #4 and #6: offline model inventory propagates coroutine cancellation; overlay shutdown cancels scan jobs before closing ML Kit clients; three tests each cover cancellation and independent resource cleanup).
- [ ] Validate offline model download/install/remove and supported language pairs (the selectable catalog now intersects ML Kit translation codes with supported OCR scripts; Language ID tags normalize into the same model catalog; a single downloaded-model inventory query replaces serial checks; explicit Wi-Fi-only installs; JVM tests passed on the corrected branch; physical download/storage and offline fallback still need device verification).
- [x] Add a screen-reader text summary and polite live updates for translated overlay content (run #237 passed; individual virtual nodes and device-level TalkBack behavior remain).
- [ ] Verify overlay geometry, clipping, rotation, density, and full accessibility behavior (partial implementation merged in PRs #7 and #14: default-display rotation/density and Android 14 captured-app-window resize events update the virtual display and ImageReader safely; geometry tests pass; physical rotation, app-window capture, foldable runtime behavior, and clipping remain unverified).

## Phase 2 — Image Translation Studio
- [x] Import a single image through Android Photo Picker into memory only (PR #28; MIME validation, EXIF orientation, bounded decode: 4,096-pixel maximum edge and 16-million-pixel maximum bitmap).
- [x] Preview comic pages with aspect-ratio-preserving layout, OCR-aligned translation overlays, pinch zoom/pan, bounded transforms, and accessible zoom/reset controls (PR #28).
- [x] Recognize OCR blocks and preserve their source-image bounding boxes so translated text remains positioned over its original bubble (PR #28).
- [x] Crop a page with drag selection, source-pixel bounds, minimum-size validation, and in-memory bitmap replacement (PR #29; run #506 passed).
- [x] Allow manual OCR correction and re-run translation for an individual bubble while retaining its original bounding box (PR #30; run #499 passed).
- [x] Display translated results as a session-only overlay/preview; images, OCR text, edits, and translations are not written to the gallery or persistent storage (PRs #28–#30; zero-retention guards passed).
- [ ] If explicit export is ever offered, require a deliberate save action and keep it outside the default one-click flow.

## Phase 3 — Translation quality
- [x] Translate independent image-studio bubbles concurrently while retaining the two-request ML Kit gate and original OCR reading order (PR #31; run #502 passed).
- [ ] Context-aware translation using neighboring bubbles and reading order.
  - [x] Gemini online overlay context enhancement merged in PR #90 (integration commit `2ba27fd3e7958832389ca0d0f1c00af336f08287`); PR workflow #1235 passed 45/45 Android 16 emulator instrumentation tests and fast validation. Offline ML Kit remains per-region, and provider-side scene-continuity quality plus physical-device behavior remain open.
  - [x] Gemini online overlay sends up to two adjacent OCR regions on each side of each 20-item request chunk as reference-only context, with the confidence-gated page-language hint. The prompt requires stable output IDs, original reading order, and treats OCR/glossary strings as untrusted data. Oversized context is dropped before failing the request. JVM tests and Android 16 emulator validation passed in run #1232; provider-side scene continuity and live quality still need evaluation. Offline ML Kit remains per-region.


- [x] Add session-only preferred terminology overrides with case-insensitive literal matching, longest-phrase precedence, and original-translation recomputation (PR #32 merged; run #518 fast validation passed).
- [x] Keep OCR corrections and terminology edits in active session memory only; discard them when the session ends (PRs #30 and #32; zero-retention guard passed).
- [ ] Complete Unicode text layout: vertical writing, CJK line breaking, and mixed scripts (grapheme-safe multi-column layout, mixed-script UAX #50 orientation, Japanese kinsoku, and mapped vertical presentation forms are implemented; Android 16 instrumentation passed 51/51 in workflow #1260. Android 7–9 fallback classification now has deterministic JVM coverage; physical Android 7–9 and real-page visual verification remain).
  - [x] Wrap long vertical CJK dialogue into grapheme-safe columns in both renderers without dropping text; preserve right-to-left column order on RTL device locales. Commit `203fc8e88210619e1c394c503151a78994340719`; run #1245 / ID `52923114290` passed fast validation, zero-retention guard, and 45/45 Android 16 emulator tests (0 failures, 0 errors, 0 skipped).
  - [x] Add mixed-script vertical orientation (UAX #50) to the floating overlay and Image Translation Studio. Android ICU `Vertical_Orientation` maps Han/Kana/Hangul upright and groups adjacent rotated Latin/digit graphemes into sideways runs; Android 7–9 use a local script/range fallback. Commit `2b29fc8e96cc92dc4c8c81855d7f28328315ee0e`; workflow #1248 / ID `52929200386` passed JVM tests, zero-retention guard, and Android 16 ICU instrumentation (47/47, 0 failures/errors/skips). Older-API fallback and real-page visual behavior still need physical-device checks.
  - [x] Add Japanese kinsoku line breaking and automated regression fixtures. Commit `19f5410dd0b4e68c590d525b9d3aa675649c9c62`; workflow #1252 / run `53059926980` passed JVM tests and Android 16 instrumentation (50/50, 0 failures/errors/skips), including the horizontal Studio kinsoku regression and overlay boundary tests. Real-page screenshot review remains open.
  - [x] Preserve UAX #50 transformed-upright and transformed-rotated semantics in both renderers, mapping supported punctuation to Unicode vertical presentation forms while retaining original text for kinsoku. Commit `16e310e71a88d9abd03ad33d47c96628b9d4e788`; workflow #1260 / run `53135491753` passed 51/51 Android 16 tests, including `androidIcuAppliesVerticalPresentationFormsToJapanesePunctuation`.
  - [x] Extend Android 7–9 fallback classification for known UAX #50 Tu/Tr punctuation before script-level upright defaults; hoist lookup sets to avoid per-code-point allocation. Commit `fcd23da1273dbb5973f044e11b45aba51821a47f`; workflow #1261 / run `53137569241` passed JVM validation and Android 16 instrumentation (51/51, 0 failures/errors/skips). Physical Android 7–9 visual validation remains required.
- [ ] Advanced background restoration/inpainting with a safe fallback.
  - [x] Fit conservative horizontal/vertical linear gradients from a 20-point perimeter sample and render them in both the floating overlay and Image Translation Studio; uncertain/high-frequency textured regions use transparent fallback.
  - [x] Verify uniform-fill and smooth-gradient reconstruction, horizontal/vertical gradient axis selection, and textured-artwork transparent fallback through JVM tests and Android 16 instrumentation. The deterministic 500-case generated high-frequency texture regression test from `9a4739ef1ae00395cf0a2672a5ac84d031c741b7` passed branch-head workflow #1242 / ID `52872068982` (fast validation, zero-retention guard, Android 16 emulator). The updated integration head also passed these gates in #1245 / ID `52923114290`.
  - [ ] Future: texture-aware inpainting that preserves line art and nearby artwork; do not claim this is solved by gradient reconstruction.
  - [x] Conservative edge-preservation guard: commits `fa2fd4f` and `57fea2c` bound gradient confidence by worst per-sample RGB residual so one strong perimeter outlier forces transparent fallback. Verified by workflow #1270 / run `53225398349` (51/51 Android 16 instrumentation tests, 0 failures/errors/skips) and revalidated in #1271.
  - [x] Replace five-point-per-edge sampling with bounded adaptive perimeter sampling at approximately 4-pixel intervals (4–128 steps per axis). Android bitmap instrumentation detects an isolated one-pixel black contour that the prior sample positions missed while preserving eligibility for a smooth gradient. Verified by workflow #1271 / run `53262278899`, Android job `164944432968`; see IMPLEMENTATION_STATUS.md for report artifact and checksum.
  - [ ] Future: texture-aware inpainting that preserves line art and nearby artwork; neither conservative gradient confidence nor denser perimeter sampling is texture-aware inpainting.


## Phase 4 — Reader and batch workflows
- [ ] Built-in comic reader for local folders and supported archives (bounded streaming ZIP/CBZ indexing, on-demand JPEG/PNG/WebP page reads, Previous/Next navigation, sequential ephemeral batch translation, and session-only SAF local-folder browsing are implemented in Image Translation Studio. A dedicated reader experience, physical memory profiling, and real-device picker/navigation checks remain).
  - [ ] Add Previous/Next page navigation for natural-sorted SAF folder images, using only the active folder session, on-demand page decoding, and no page cache.
- [ ] Batch translation only as an ephemeral active session; cancellation or exit must purge all intermediate page data (no resumable persistent queue). **Implemented and merged in PR #67**: sequential CBZ/ZIP page translation reuses offline OCR/translation, exposes page progress and cancellation, retains per-page OCR/translation metadata only in the open studio, preserves edits and terminology, and retires each decoded bitmap before loading the next. Push run #949 and PR run #950 passed unit tests, the zero-retention guard, and Android 14 instrumentation (27 tests, 0 failures/errors/skips). The post-merge milestone APK workflow #951 is still running; batch-specific physical-device/runtime cancellation and large-archive memory tests remain outstanding.
- [x] Add session-only local-folder browsing using Android's Storage Access Framework tree picker. The selected tree URI exists only in the open studio; no persistable URI permission is taken. Supported image files are enumerated with bounded metadata, natural filename ordering, nested folder navigation, and on-demand one-page decoding. No broad storage permission, content copy, archive extraction, or reading history is added. Android 16 run #1154 passed all six `LocalFolderSessionImporterAndroidTest` cases, including provider failure handling, 500/501 entry bounds, nested document IDs, cancellation-signal propagation, and no persistent URI grant. Third-party DocumentsUI/OEM/cloud-provider compatibility and physical-device tests remain.
- [x] No translation export, save-to-gallery, library copy, or history feature in the default product; translated output exists only on-screen during the active session.
- [ ] Session-only series context; no persisted page text, glossary content, bookmarks, reading history, or per-series content metadata.

## Phase 5 — Performance, privacy, and release readiness
- [x] Add and validate a CI source guard against page-content persistence APIs (run #333 passed across 23 production Kotlin files and 20 reviewed settings keys; full device/runtime audit remains outstanding).
- [ ] Profile OCR/translation latency, memory, battery, and large-page behavior. Compare Fast versus Full OCR cold/warm scan behavior, peak native memory, and CPU on low-end physical Android devices; do not infer improvements from lazy initialization alone. Add benchmarks for UTF-8 chunk preparation, bounded HTTP response handling, provider request counts, and large image/archive workloads.
- [ ] Complete zero-retention audit across files, databases, cache, logs, backups, gallery, and process-death recovery (static source inspection has found no page-content persistence path; device/runtime and provider verification remain).
- [x] Per-session disclosure and explicit opt-in before cloud text transmission; no default uploads. Provider-side retention is disclosed and remains subject to provider terms.
- [ ] Tablet, foldable, landscape, and accessibility validation.
- [ ] Android 16 / API 36 release migration — AGP/Kotlin/Compose toolchain, SDK 36, core edge-to-edge, studio IME/cutout handling, predictive system back, explicit studio close, adaptive 560dp/960dp large-window bounds, optional notification startup UX, and foreground-promotion failure handling are merged and Android 16 emulator-verified. Physical-device API 13–16 MediaProjection lifecycle, OEM insets/IME, tablet/foldable behavior, TalkBack and the verified ARM64 candidate install remain open.
  - [x] Upgrade AGP to 8.9.1; align Kotlin/Compose compiler plugins to 2.2.21 and CI Gradle to 8.11.1 (PR #79; post-merge validation pending).
  - [x] Move compileSdk and targetSdk to 36; compile and Android 16 instrumentation pass in PR #79. Remaining: full lint/API/manifest/dependency audit.
  - [x] Enable edge-to-edge for MainActivity; apply safe-drawing and IME insets to primary content and derive system-bar icon contrast from the selected theme. Remaining dialogs and secondary surfaces require audit.
  - [ ] Audit edge-to-edge behavior in dialogs, display cutouts, and gesture navigation across all app surfaces.
    - [x] Apply safe-drawing and IME insets to the near-full-screen Image Translation Studio dialog; resize the activity for IME inset delivery; keep the settings editor scrollable above the keyboard. Verified by branch-head run #1126 / job 160369582083 (Android 16 emulator); settings IME/cutout behavior still requires physical-device verification.
    - [x] Add Android 16 instrumentation proving the studio's non-scrollable close action remains visible on edge-to-edge displays. Predictive-back and remaining secondary-surface coverage stay open. The studio close-action visibility instrumentation passed on Android 16 emulator.
  - [ ] Migrate back handling to predictive-back-compatible APIs; test system back gesture, toolbar back, and exit flows.
    - [x] Explicitly enable `android:enableOnBackInvokedCallback` and verify a real left-edge system gesture dismisses the studio dialog on Android 16 emulator (run #1127, job 160372709350; 41/41 instrumentation tests passed). Toolbar/exit and busy-session back behavior remain open.
    - [x] Add a visible studio-toolbar close action and route toolbar, footer, system-back, and outside-tap dismissal through one busy-state policy; existing Cancel remains available during processing. PR #84 merged as `548bf0e25dfce256c87034454567d795ccd6222e`; push #1136 and PR #1137 passed 43 Android 16 tests (0 failures/errors/skips), including toolbar close/return-home and idle/busy JVM policy tests.
  - [ ] Test resizable activity/window-size changes, rotation, split-screen, and 600dp+ large screens under Android 16 behavior.
    - [x] Constrain the home column to 560dp and the studio surface to 960dp. The actual-container assertions ran at 1,200dp in run #1131 (42/42, artifact `17981053313`, SHA-256 `610fae1291ce44ee7f62cdab5a7998489b7f8a53986f9e3a6a37d6203db09139`) and were revalidated after merge in run #1149 (44/44, artifact `17983487489`, SHA-256 `f5247abd2d7cef0ad76011ce0b9fc753f7fa24f966a95d845f98702b49b6e015`). `AdaptiveWindowLayoutTest.homeAndStudioKeepReadableMaximumWidthsOnLargeLandscapeWindow` passed. Physical tablets/foldables and OEM resizing remain open.
  - [ ] Revalidate MediaProjection and foreground-service start/stop, notification permission/denial, system Stop chip, lock/unlock, another projection starting, and process death across Android 13–16 on physical devices. Emulator coverage verifies application logic but does not simulate all OEM/system UI behavior.
  - [x] Run Android 16 emulator instrumentation on the latest merged head: post-merge run #1149 / ID `52127949061` passed fast validation and all 44 Android 16 tests (0 failures/errors/skips); report artifact `17983487489`, SHA-256 `f5247abd2d7cef0ad76011ce0b9fc753f7fa24f966a95d845f98702b49b6e015`. A milestone ARM64 phone APK build/install verification is being triggered by this checkpoint; production signing and physical-device installation remain separate.
  - References: Google Play target API policy (https://support.google.com/googleplay/android-developer/answer/11926878), Android 16 behavior changes (https://developer.android.com/about/versions/16/behavior-changes-16), AGP/API compatibility (https://developer.android.com/build/releases/about-agp).
- [x] Resolve R8/Kotlin 2.2 metadata compatibility. AGP 8.10.1 with Kotlin/Compose 2.2.21 and Gradle 8.11.1 completed `minifyPhoneWithR8` and `minifyReleaseWithR8` successfully in workflow #1273 without the former Kotlin metadata parsing warnings; the disposable release APK v2 signature and ARM64 checks passed.
- [x] Complete Node 24 GitHub Actions runtime migration. `checkout@v5`, `setup-java@v5`, the pinned Android emulator runner, and `upload-artifact@v7` all declare Node 24; `setup-gradle@v6` is composite. Build workflow #1274 executed both v7 artifact uploads successfully. The secret-backed release workflow references the same v7 upload action, but its production signing path remains a separate release gate.
- [ ] Release signing and reproducible release workflow.
  - [x] Add environment-backed release signing and a Gradle signing preflight; no keystore material is stored in source control.
  - [x] Add manual/tag-triggered release workflow with missing-secret handling, ARM64-only packaging checks, APK signature verification, SHA-256, and artifact upload.
  - [x] Add milestone CI smoke build using a disposable key to verify the release Gradle path and APK signature without the production key (workflow #1083 passed; temporary certificate was verified and the key removed).
  - [ ] Configure the stable signing key as GitHub Actions secrets and produce the first signed release artifact; verify its certificate digest and update continuity.
  - [ ] Increase versionCode/versionName for the first distributable release and publish the verified artifact.
- [ ] Physical-device smoke tests and crash-free verification.

## Phase 6 — Continuous product and engineering improvement
This is a permanent, recurring workstream, not a one-time milestone. Every ARISE cycle must inspect for new opportunities, research relevant solutions, add worthwhile work to this roadmap, and implement the highest-value improvements.

- [ ] Maintain a recurring UX/UI audit across onboarding, overlay, settings, dialogs, typography, contrast, motion, responsive layouts, and visual consistency; record actionable findings and screenshots where available.
- [ ] Maintain an accessibility audit covering TalkBack navigation, semantic labels, focus order, touch targets, dynamic text, contrast, reduced motion, and keyboard/switch access. PR #37 adds a polite live-region semantic and an Android UI semantics test for Image Translation Studio status updates; device TalkBack announcement behavior still needs physical-device verification.
- [ ] Maintain an OCR and translation quality benchmark with representative multilingual comic samples, measurable accuracy/latency metrics, and privacy-safe test fixtures that contain no private user pages.
- [ ] Profile memory, battery, CPU, storage, and latency on representative low-, mid-, and high-tier Android devices; prioritize measurable regressions and improvements.
- [ ] Review Android platform changes, dependency updates, security advisories, and ML Kit/provider changes; adopt updates only after compatibility, privacy, license, and cost review.
- [ ] Audit architecture and lifecycle boundaries periodically for structured concurrency, cancellation, resource ownership, error recovery, and testability.
- [ ] Expand automated tests for regressions, edge cases, process recreation, permissions, offline behavior, and zero-retention cleanup; clearly separate compiled tests from tests actually executed on devices.
- [ ] Improve CI reliability and efficiency with evidence-based caching, flaky-test diagnosis, actionable logs, reproducible builds, artifact integrity checks, and APK provenance.
- [ ] Evaluate new open-source or local-first capabilities that improve reader experience without introducing mandatory paid services, unnecessary permissions, or content retention.
- [ ] Reassess completed features when user feedback, new research, platform changes, or runtime evidence identifies a better approach; preserve existing behavior unless a verified improvement justifies change.

## Execution order

Always fix regressions and security/lifecycle issues before adding major features. Work in small increments; update this roadmap as evidence changes. At every development cycle, independently research and prioritize improvements rather than waiting for new user instructions. Keep the roadmap living, but do not inflate it with speculative features: each new item must have a clear user or engineering benefit, a reason to do it, and a way to verify it.


### Latest merged milestone evidence
- PR #32 merged: `70e41462d47cbd4f92753cec1b0302b3c76a6980` (session-only preferred terminology).
- PR #33 merged: `d7dbc6d17f801eb1074fbfb5ecb8feafab4b9f94` (Android 14 emulator OCR execution and gated APK workflow).
- Run #529 passed unit tests, zero-retention guard, all four Android 14 OCR instrumentation fixtures, APK assembly, checksum verification, and artifact upload.
- APK SHA-256: `2bbc2c7d6dc090baeabf404c88714466d2800962a5e148016dca0377ce54c806`; artifact ID `17419854110`.
- Emulator OCR report: 4 tests passed, 0 failures. Physical-device and full overlay runtime verification remain outstanding.


### Latest overlay typesetting improvement
- PR #34 merged as `e0b7ef0aa05fa5b227d010e8186ee4b386f5b93d`.
- Run #537 passed unit tests, zero-retention guard, and Android 14 emulator OCR fixtures (4/4).
- The overlay wrapper now tokenizes Unicode code points instead of UTF-16 code units and uses Unicode script metadata for Han/Hiragana/Katakana/Hangul. A font-fit fallback mismatch was corrected.
- Remaining validation: real-device rendering, vertical text, dynamic font sizes, and OEM font fallback.


### Online-mode efficiency and safety backlog
- [ ] Measure online request count, provider latency, retries, and cancellation under real-world OCR text; optimize without breaking per-bubble alignment or exceeding provider limits.
- [ ] Validate keyless provider availability and rate-limit behavior; keep API-key providers optional and never silently send content to a different provider.
- [ ] Benchmark memory and CPU use of response parsing and chunk preparation on low-end devices; MyMemory now caps response bodies at 32 KiB and Gemini caps request/response bodies at 128 KiB while retaining bounded concurrency.


### ZIP/CBZ archive-reader groundwork
- [ ] Complete PR-head verification and integration for the bounded streaming ZIP/CBZ archive reader. Current implementation supports ordered metadata indexing and on-demand JPEG/PNG/WebP bytes with no extraction; archive picker, page navigation, decoded bitmap lifecycle, and ephemeral batch workflow remain.
- [ ] Profile archive indexing and page decode on low-end physical devices before increasing default entry/size limits.


### Offline-first model-management progress
- [ ] Verify the OCR-aware offline catalog and model manager on physical devices: all selectable languages must be available in both the translation SDK and the app's OCR layer; model installs must be user-triggered and Wi-Fi-only; missing models must never cause automatic online fallback.
- [ ] Record actual model pack sizes and post-install storage use from device measurements; do not hard-code an estimated size.
- [ ] Verify offline translation with airplane mode after model installation, and verify online mode requires separate session consent each time.

### Low-resource OCR progress
- [ ] Verify lazy recognizer creation and Fast-mode client retirement on Android 14 emulator and physical low-end devices. Full coverage must continue to run every selected recognizer; Fast mode must still recreate clients when a different/mixed script needs fallback.
- [ ] Record cold-start and warm-scan latency, peak Java/native memory, CPU time, and battery impact before marking a performance gain complete.


### Lazy language-identification resources
- [ ] Validate that Latin and ambiguous Han-only text lazily allocates Language Identification, while distinctive Korean/Japanese script text can use script detection without creating that extra client.
- [ ] Verify close/cleanup races with active language-ID requests on emulator and physical devices; record native memory before and after session close.
- [ ] Keep optional online providers bounded by request and response bytes. Verify provider errors and oversize results fail safely without retaining OCR text or triggering undisclosed provider fallback.


### Resolution-aware Fast OCR
- [ ] Verify 1,920-pixel Fast-mode OCR working-resolution cap for both overlay captures and studio imports; confirm Full mode remains source-resolution and bounding boxes map correctly at fractional scales.
- [ ] Benchmark OCR accuracy, warm/cold latency, and peak native memory across text sizes and scripts on low-end physical devices before considering a different Fast-mode cap.
- [ ] Confirm the temporary scaled bitmap is recycled on success, cancellation, OCR failure, and out-of-memory failure without retaining source pages beyond the session.

### OCR detection and replacement reliability (active priority)
- [x] Prevent Han-dominant OCR text from being confidently accepted as English when language identification returns `en`; preserve uncertainty unless a non-English signal is available, in both offline and online translation (PR #47, run #767).
- [x] Add Android 14 page-context language-identification fixtures for Spanish, Hindi, Filipino, French, and Indonesian; retain Japanese/Korean/Chinese OCR fixture coverage (PR #55; 22/22 Android 14 tests passed).
- [ ] Validate language identification and overlay accuracy with real comics on physical devices, including mixed scripts, vertical writing, and low-resolution captures.
- [x] Extract deterministic OCR duplicate-text selection into a pure policy; prefer target-script text over Latin noise, then use confidence margin and compact-text length as tie-breakers. Seven JVM tests cover Latin/Kana/Hangul/Han/Devanagari, the 0.06 confidence boundary, and length/tie fallbacks (PR #63 merged; both push and PR validation passed, including 22/22 Android 14 tests).
- [ ] Benchmark real OCR fixture recovery, duplicate suppression, and bounding-box alignment across Latin/Kana/Hangul/Han; measure low-end physical-device behavior before changing thresholds.
- [x] Distinguish no detected text from detected-but-untranslated text in the overlay, with actionable OCR/source-model hints; `OverlayScanStatusPolicy` isolates the three states and four JVM tests passed on PR #61 push/PR validation runs 50983021619 and 50983037037 (22 Android 14 instrumentation tests each). Physical-device toast visibility remains unverified.
- [x] Expose state-specific, actionable TalkBack descriptions for the floating overlay's `NO TEXT`, `NO RESULT`, and `NO TRANS` states; JVM assertions and both Android 14 PR #62 validation runs passed (22 instrumentation tests each). Physical-device TalkBack announcement behavior remains unverified.
- [ ] Inspect expanded text replacement patches for collisions, contrast, clipping, and long translated dialogue on Android 14 and a low-end physical device.
- [x] Add a manual source-language override for ambiguous language identification, including short Latin dialogue (PR #48 merged; the selected language is applied consistently to floating offline/online scans and Image Translation Studio; the preference stores only a language code).
- [x] Add offline Devanagari OCR and Hindi to the offline source-language catalog; keep full recognizer coverage for Devanagari in Fast mode until a reliable pre-OCR mixed-script classifier exists (PR #55; Android 14 validation passed).
- [x] Preserve Indic combining marks during OCR sanitization and translation-overlay result validation so short Hindi text is not discarded (PR #55; regression fixtures passed).
- [x] Distinguish short, valid Devanagari translations from punctuation-only or corrupted output in the floating overlay quality filter (PR #54 merged; 17 Android 14 tests passed).


### Language confidence and script ambiguity
- [x] Replace concatenated page-level language identification with bounded independent OCR-region samples and unanimous language consensus; require at least two confident regions and 16 letters, return no page hint on disagreement, preserve Han ambiguity, and avoid forcing a language on mixed Kana/Hangul regions. Offline/online managers share the policy; Android 14 mixed Spanish/French and Japanese/Spanish fixtures added. CI validation pending.
- [ ] Benchmark per-region language consensus on real multilingual comic pages and low-end physical devices; measure false-confidence rate, page-hint latency, and behavior when only one region is confidently identified. ML Kit assumes one language per input string (https://developers.google.com/ml-kit/language/identification/android).
- [ ] Compare confidence thresholds with generated multi-language page fixtures, including short Spanish/French/Filipino bubbles and punctuation-heavy OCR.
- [ ] Confirm ambiguous Han-only phrases can be manually overridden and do not silently default to English or Chinese.
- [ ] Verify regional tags and Filipino code mapping remain consistent from OCR identification through the offline model picker and online provider.


## Long-page tiled OCR

- Long portrait/landscape comic strips preserve the short-edge lettering scale in Fast mode rather than shrinking the complete strip to one 1,920-pixel bitmap.
- OCR processes oversized pages sequentially as 2,560-pixel tiles with 256-pixel overlap, restores detections to original page coordinates, and merges duplicate detections across tile seams.
- Temporary tile bitmaps are recycled after each tile. The original page remains session-owned and follows the existing zero-retention cleanup path.
- JVM tests cover tile grids, overlap, and bounds; the Android 16/API 36 emulator fixture checks OCR at the top and bottom of a generated 4,000-pixel page (run #1154).
- Physical-device memory, speed, and accuracy measurements remain outstanding; emulator validation is not represented as a physical-device benchmark.


### Latest verified milestone — multilingual OCR and overlay integration (2026-12-22)
- PR #55 merged as `005dbc5ea91414ef855f6d8d13a991db43b4cb31`.
- Push workflow run #50903966335: **success** — JVM tests, zero-retention guard, Android 14 OCR/language-identification instrumentation (22 passed, 0 failures), APK assembly, APK verification, and artifact upload.
- Pull-request validation run #50903976162: **success** — same 22 Android 14 instrumentation tests; milestone APK correctly skipped on the PR event.
- Universal debug APK: 124,150,083 bytes (119 MiB); SHA-256 `e5b85ac1643adbf4d09fe55971b52fbf545edd691bd5582e4e7c0cd5e6500ba9`; artifact ID `17482981907`.
- APK includes arm64-v8a, armeabi-v7a, x86, and x86_64 native libraries. Physical-device installation, runtime, OCR accuracy, battery, and TalkBack checks remain outstanding.


### PR #58 — MediaProjection callback teardown hardening (2026-12-22)
- Merged commit: 3e19414acf41b26cd3fc965d1ef4b28ebf2056b8.
- The overlay service retains the registered MediaProjection.Callback, unregisters it during app-initiated teardown, and releases capture resources when the system ends projection.
- PR push run 50979268649 and PR validation run 50979291102: fast validation and Android 14 multilingual OCR passed; APK job skipped as expected.
- Integrated milestone run 50979085024: fast validation and Android 14 multilingual OCR passed; no APK artifact was produced by this run.
- Physical-device status-chip stop, lock-screen stop, rotation/window-resize, and repeated-session checks remain outstanding. See TESTING.md.
- The merge triggered milestone APK run 50980634556; artifact and checksum are pending verification at this checkpoint.


### Projection-stop cancellation hardening (2026-12-22)

- System-initiated MediaProjection stop now cancels child scan jobs before retiring capture resources, clears overlays and area selection, resets per-session online consent, and stops the service through ordered best-effort teardown.
- JVM tests verify the required teardown order and confirm one cleanup exception cannot skip the remaining steps.
- Android status-chip/lock-screen stop during an active OCR or translation job remains a physical-device verification item.


### Ephemeral CBZ/ZIP import and page navigation (2026-12-22)

- The Image Translation Studio now offers a system document picker for ZIP/CBZ archives and an in-memory ordered page index with Previous/Next navigation.
- Only the selected page is read from the archive and decoded into the existing bounded image session. Archive entries are never extracted to disk; encoded page bytes are zeroed after decode; the archive URI and metadata exist only while the studio remains open; no persistent URI permission is taken.
- Archive indexing and on-demand page reads check coroutine cancellation at stream read boundaries. The active session still owns one decoded page bitmap at a time.
- Push run #933 / ID `50994116303` passed JVM tests, the zero-retention guard, and Android 14 instrumentation (23 cases, 0 failures/errors/skips); test artifact ID `17519453322`.
- Push run #936 / ID `50995606281` on corrected branch head `9305df21f8fc98a360754f65d7c0c4ba3f27b93e`: **success** — JVM unit tests, zero-retention guard, and Android 14 instrumentation passed. The Android report artifact ID `17521200668` was downloaded and verified: 23 cases across five test classes, 0 failures, 0 errors, 0 skipped. The JVM unit-test log reports `BUILD SUCCESSFUL`; the source guard scanned 55 Kotlin files and 21 reviewed settings keys.
- This is archive import/navigation groundwork, not a completed reader: local-folder browsing, automated picker/navigation integration coverage, multi-page batch translation, physical memory profiling, and real-device validation remain.

## Invariant and performance audit — active

- [x] Add seeded generated properties for image sampling, OCR coordinate restoration, OCR tile coverage/count bounds, reading-order permutation, duplicate OCR selection, natural folder comparator laws, overlay patch geometry, capture crop geometry, and resource retirement.
- [x] Add generated UTF-8 chunking and archive page ordinal round-trip properties.
- [x] Bound OCR tile-grid allocation to 4,096 tiles before allocating coordinate lists.
- [x] Repair Int overflow in OCR tile start/end calculations and reading-order center/overlap arithmetic; retain explicit near-limit counterexamples.
- [x] Cache overlay replacement geometry between data/size changes and reuse compiled whitespace regex patterns on hot paths.
- [x] Expand generated tests to HTTP response boundaries, archive limit combinations, OCR script/language consensus, and coroutine cancellation interleavings.
  - [x] OCR language/script/cancellation properties: `GeneratedLanguageIdentificationInvariantTest` covers 1,000 confidence-candidate samples with permutation invariance, 1,000 page-consensus samples, 500 minority-disagreement cases, 1,000 script-precedence samples, 250 cancellation propagation cases, and 250 ordinary-failure fallback cases. PR #87 push workflow #1179 / ID `52334956650` passed fast validation and all 45 Android 16 emulator tests.

  - [x] Add and verify seeded HTTP-response boundary properties for exact UTF-8 byte limits, multibyte payloads, and short-reading InputStreams. The 300-case deterministic property suite passed JVM fast validation and Android 16 run #1157 / ID `52325505270` on commit `efa4896bf1a42ec9d05183e5eb0c50dc47b548d4` (45/45 instrumentation tests also passed).
  - [x] Add seeded archive-limit combinations for compressed bytes, entry/page count, expanded byte budgets, and entry-name lengths. The 120-case deterministic ZIP property suite passed JVM fast validation and Android 16 run #1159 / ID `52327059879` on commit `c27c9368740f7490d654e2ad8fbed11bcb659d5a` (45/45 instrumentation tests also passed).
- [ ] Add benchmark harnesses for cold/warm OCR, provider translation, overlay frame time, peak Java/native memory, and battery; do not claim 100× until measured on representative devices.
- [ ] Complete the Android-bound invariant audit for SAF provider behavior, ML Kit task lifecycle, Compose render leases, process death, and zero-retention at runtime.
- [ ] Inventory dead-code candidates with call-graph/resource/manifest evidence; remove only proven-unreachable code and verify the full build. Do not target a deletion percentage.


- [x] Add Android instrumentation around `ImageSessionImporter` ownership transfer, cancellation at the dispatcher return boundary, EXIF fallback, and bitmap recycling (PR #76 merged as `7a54398cf73d248acdb48869692f05705740f0f5`; push run #1050 and PR run #1051 passed fast validation and Android 14; PR report artifact `17658599466`: 39 tests, 0 failures/errors/skips).
- [x] Add a controllable SAF test provider for `LocalFolderSessionImporter`: missing columns, null cursor, provider exception, 500/501 entries, cancellation signal, nested document URI, and no persisted grant.
- [ ] Add archive importer instrumentation for cancellation before/after decode and verify encoded byte arrays are cleared on success, failure, and cancellation.

- [x] Replace per-box O(n) neighbor scans and O(n²) temporary neighbor lists with four sorted edge indexes and O(log n) nearest-neighbor lookups per OCR box; verify exact equivalence against the reference scan with generated inputs.

- [x] Recycle the already-decoded source bitmap when EXIF orientation allocation throws `OutOfMemoryError`; add Android instrumentation for the failure path.


## Invariant/performance milestone merged — 2026-12-23

- PR #72 merged into `improve/irisora-overlay-polish` as `bbce594fd141f46c87d70759e6118f1c7a3b4a52`.
- Source PR checks passed: push run #987 / ID `51105005670` and PR run #988 / ID `51105025930`; both passed JVM unit tests, the zero-retention guard, and Android 14 instrumentation.
- The PR Android report artifact is `irisora-android-test-results`, ID `17568515746`. The milestone APK job was skipped in PR validation and must be run from the merged branch.
- Generated invariant coverage, tile-count bounds, integer-overflow repairs, OOM bitmap ownership cleanup, and O(n log n) overlay-neighbor indexing are merged.
- Remaining verification: physical-device memory/frame-time/TalkBack and runtime zero-retention; further SAF provider and archive cancellation instrumentation; additional HTTP/archive boundary and coroutine interleaving properties.


### Verified invariant/performance milestone APK — 2026-12-23
- Post-merge workflow #995 / ID `51108601182`: **success** — fast validation, Android 14 instrumentation, APK assembly, checksum verification, and artifact upload passed.
- APK artifact `irisora-debug-apk`, ID `17568349816`; extracted APK size 124,215,619 bytes; SHA-256 `870cca44a55850908c259eef0d0759f6a367650db5930f904ec134edca6c81e0`.
- Downloaded ZIP SHA-256 `e40741890bb9912f7c312bb5dc74dd96b9109aa2e068e4f69ad08687ff48a7f6`; ZIP and APK archive integrity checks passed.
- Physical-device installation, UI interaction, low-memory behavior, and TalkBack remain unverified.

### SAF provider integration coverage — verified and merged — 2026-12-23
- PR #75 was squash-merged into `improve/irisora-overlay-polish` as `365fcafccb1d88ff49cfe7effe4d13091f7ab93f`.
- PR run #1043 / ID `51280565333` and post-merge run #1044 / ID `51284214795` both passed fast validation and Android 14 instrumentation.
- Post-merge Android report artifact ID `17642327559`; JUnit: 34 tests, 0 failures, 0 errors, 0 skipped. All six SAF provider cases passed, including cancellation-signal propagation, 500/501 truncation, nested IDs, provider failures, and no persistent URI grant.
- Physical third-party DocumentsUI, OEM-specific providers, removable media, cloud-backed folders, and physical-device behavior remain unverified.


## APK size optimization — planned verification

- [x] Add an optimized, R8-minified, resource-shrunk phone build variant restricted to arm64-v8a; retain the universal debug APK variant for x86_64 emulator instrumentation.
- [x] Build and inspect the optimized APK; confirm it contains only arm64 native libraries and preserves multilingual ML Kit OCR and on-device translation features.
- [x] Record before/after APK byte size and SHA-256 from a successful milestone workflow. Do not claim a size reduction until the artifact is built and measured.
- [ ] Test installation and core translation flows on a physical arm64 Android device. The optimized variant uses the CI debug signing key and is not a Play Store release-signing setup.
- Rationale: inspection of the 124,215,619-byte universal APK found native ML Kit libraries duplicated across x86, x86_64, armeabi-v7a, and arm64-v8a. The two x86 ABI sets alone account for about 57.7 MiB. Removing x86/x86_64 from a phone-specific artifact is appropriate for arm64 phones while retaining universal debug for emulator instrumentation.


### Verified smaller phone APK — 2026-12-24
- Workflow #1067 / ID `51380980657` on `perf/irisora-smaller-phone-apk` commit `6af99788445aeef1d22923c5e82a3b1f827dc7de`: fast validation passed, Android 14 instrumentation passed, and optimized APK build/upload passed.
- Artifact `irisora-phone-arm64-apk`, ID `17684550409`; APK size 34,798,504 bytes (33.19 MiB), down from 124,215,619 bytes (118.46 MiB): 89,417,115 bytes / 71.99% smaller.
- APK SHA-256: `3a48cf6d74beebd8593a074d8d60c26705d32ef9fd57e077a9497ce3258388c0`.
- Artifact ZIP SHA-256: `3465dfbeb386a2de833a7b578e2dfc9ee5552e3462cd6a2adb5e576d141dc50a`; downloaded ZIP integrity and APK ZIP integrity both passed.
- Inspected APK contains only `arm64-v8a` native libraries; no `armeabi-v7a`, `x86`, or `x86_64` payloads. Existing multilingual OCR assets and translation dependencies remain packaged.
- Physical-device install/translation smoke test remains outstanding. The `phone` variant uses CI debug signing and is not a production release-signing configuration.


### Android 16 migration implementation batch — 2026-12-24
- Implementation branch: `platform/irisora-android16-api36`, based on integration commit `39105e731fa4657a81ddd80af9dea719d7deb083`.
- Source changes: AGP 8.9.1, Kotlin and Compose compiler plugin 2.2.21, Gradle CI 8.11.1, compile/target SDK 36, Android 16 emulator CI, edge-to-edge window setup, safe-drawing/IME insets, and theme-aware system-bar icon contrast.
- Verification is pending until branch fast validation, Android 16 instrumentation, lint, and milestone APK jobs reach terminal results. No migration subtask is complete based on code changes alone.


## MediaProjection reader-lease race coverage — 2026-12-24

- [ ] Add and verify deterministic concurrency coverage for the ImageReader lease-retirement boundary and cancellation cleanup.
- Acceptance: race final lease release against resource retirement repeatedly; prove close executes exactly once; cancel an in-flight leased operation after retirement and prove its final lease release closes the resource.
- Implementation branch: `test/irisora-projection-lease-races`; PR #80 targets `improve/irisora-overlay-polish`.
- Verification is pending the current PR/push fast-validation workflows. These JVM tests exercise the lease policy used by `ScreenCaptureManager`; they do not replace Android system-stop, screen-lock, rotation, or OEM physical-device tests.


### OCR region replacement — gradient reconstruction batch (2026-12-24)
- Implementation branch: `improve/irisora-overlay-polish`.
- Current source head: `a7a7bd4a05005df3173151c6bbce35b442c85673`.
- Added a pure Kotlin least-squares RGB gradient estimator that compares horizontal and vertical fits, selects the lower-residual axis, and computes a confidence score. Low-confidence textured/irregular samples retain the transparent fallback.
- Wired sampled gradient endpoints through all three floating-overlay construction paths and the Image Translation Studio preview; the renderer uses a linear shader/Compose gradient only for the default lens/bubble-reconstruction mode.
- Added JVM regression cases for uniform fills, smooth vertical gradients, smooth horizontal gradients, textured-artwork fallback, uncertain gradients, and empty samples.
- Implementation is committed but CI is not yet verified. Workflow #1113 / ID `51612286689` targets the current head and was queued at last observation. Earlier runs #1110–#1112 were cancelled by branch advancement; they are not passes or test failures.
- Full texture-aware inpainting remains explicitly unfinished. Physical-device visual checks on gradients, line art, manga screentones, and overlapping bubbles remain outstanding.


### Long translated dialogue fitting — PR #82 (2026-12-24)
- Implementation branch: `feature/irisora-studio-text-fit`, head `6dbe939f5120c70ff30ac2e8eb54057e584c7f81`.
- PR #82 targets `improve/irisora-overlay-polish`: https://github.com/kage049754/Webtoon-Translator/pull/82.
- Removes the studio preview's six-line truncation cap and uses Compose visual-overflow feedback to progressively fit long dialogue, with a bounded 4.5sp minimum. The pure layout estimator no longer clamps estimated lines to six.
- A JVM regression test covers long dialogue in a constrained region. Push workflow #1116 / ID `51612870594` and PR workflow #1117 / ID `51612959289` were running at this checkpoint. Do not merge until both latest-head checks pass.
- Preview behavior is session-only; no translation or layout content is persisted.


### Artwork-safe text expansion — PR #83 (2026-12-24)
- Implementation branch: `feature/irisora-artwork-safe-bounds`, head `b9dea908c24e27c1b05a967825a9c381b34443af`.
- PR #83 targets `improve/irisora-overlay-polish`: https://github.com/kage049754/Webtoon-Translator/pull/83.
- Replacement-region expansion now depends on background confidence: textured/irregular regions retain the original OCR bounds, uncertain gradients get only modest expansion, and high-confidence bubble fills keep the existing neighbor-safe expansion.
- The same rule is applied to the floating overlay and studio preview. JVM tests cover low-, medium-, and high-confidence behavior.
- Push run #1118 / ID `51613656504` and PR run #1119 / ID `51613701802`: fast validation passed; Android 16 emulator instrumentation was in progress at the last observation.
- PR #82 was merged after PR #83 was opened, so PR #83's base is behind integration and its mergeability is false until the branch is synchronized. After #1118/#1119 reach terminal success, merge the latest integration head into the PR branch without overwriting its changes, then rerun push/PR validation before merging.


### HTTP request resource-retirement ordering — regression fix in verification (2026-12-24)
- Post-merge workflow #1120 exposed a timing-sensitive failure in `CancellableHttpRequestTest.disconnectsConnectionAfterSuccessfulRequest`: the continuation could resume before `HttpURLConnection.disconnect()` ran in the worker's `finally` block.
- The request wrapper now atomically claims and disconnects its active connection before resuming success, propagating request failure, or propagating cancellation. The existing cancellation handler and finalizer share the same compare-and-set ownership so disconnect remains exactly-once.
- Added a regression test proving the connection is disconnected before an IOException reaches the caller.
- Fix commit: `4655430406bcf6819577c882e0455605164999fe`. Validation run #1121 / ID `51615277114` was in progress at the last observation; do not mark the fix verified until unit tests and the zero-retention guard pass.


### Verified artwork-safe expansion and MediaProjection lease regressions — 2026-12-25
- PR #80 (reader-lease race and cancellation coverage) is merged; merge commit `4be4573a0222df1ff30e6745d9d43491fecec8ef`.
- PR #83 (confidence-aware replacement bounds for textured artwork, plus the synchronized long-dialogue studio fit) is merged; merge commit `9b24956fdd7e3089e92162fcae3bff4b4e1b1261`.
- Both PR #83 head workflows #1122 / IDs `51615486586` and `51615495597` completed successfully. Fast validation, zero-retention source guard, and Android 16 emulator instrumentation passed on synchronized PR head `fbe24eea87a4e2e67313f3e5eca65735223101a8` (jobs `159538016721`, `159539175936`, `159538047786`, `159539321375`).
- The integration fix workflow #1121 / ID `51615277114` completed successfully: fast validation job `159537325897`, Android 16 instrumentation job `159538703683`, and milestone APK job `159542368442` all passed. Its emulator report artifact `17779798244` contains 39 tests, 0 failures, 0 errors, and 0 skipped (ZIP SHA-256 `e3aa946d6229017ad2970065650431bb8efda6e5e4ffe9c92b00f1de9156dd80`).
- APK artifact `17781326484` from run #1121 was downloaded and verified: ZIP size 17,905,669 bytes, ZIP SHA-256 `df9949e0aedba895808a9349e6e051472b7147cc7b0c7b7e4e68e7be54e129b6`; contained APK size 34,801,343 bytes, APK SHA-256 `8c9b40efb9ebaecaa58dfed2f195ae409993252ea043eb3a94e740aa89954b83`; ZIP and APK integrity checks passed; native ABI is arm64-v8a only. Important: this artifact was built at pre-PR-#83 head `4655430406bcf6819577c882e0455605164999fe`, so it is not the post-merge candidate. A fresh milestone build is requested by the status checkpoint commit.
- Remaining: textured/screentone artwork restoration is still conservative fallback, not texture-aware inpainting; physical-device validation and production signing remain open.


## OCR performance evidence — 2026-12-28

- [ ] Establish a repeatable, privacy-safe multilingual OCR performance baseline on Android hardware.
  - [x] Add an Android instrumentation harness using synthetic in-memory Latin, Korean, Japanese, Chinese, and Devanagari fixtures; measure initial Fast, warm Fast, and Full OCR elapsed time. Diagnostics contain fixture identifiers, image dimensions, and timings only, never OCR output.
  - [x] Verify the benchmark on Android 16 emulator and record actual timing output from CI run #1154; compare Fast/Full trade-offs without introducing runner-dependent pass thresholds.
  - [ ] Repeat on representative low-, mid-, and high-tier physical devices; record model cold-start, warm latency, peak memory, and battery impact before changing recognizer defaults.
  - Rationale: ML Kit documents that image resolution/focus affect accuracy and that smaller inputs can reduce latency, but recommends retaining enough pixel detail (roughly 16–24 pixels per character). Measure the existing policy before changing image scale or recognizer selection. Reference: https://developers.google.com/ml-kit/vision/text-recognition/v2/android.
  - Emulator evidence: run #1154 / API 36, synthetic in-memory fixtures only. Initial Fast / warm Fast / Full (ms): Latin 602/381/341; Korean 388/88/326; Japanese 423/114/472; Chinese 333/340/218; Devanagari 356/259/260. Across five fixtures, arithmetic means were 420.4/236.4/323.4 ms and medians were 388/259/326 ms. These are runner-specific emulator observations, not thresholds, real-comic accuracy results, or physical-device performance claims.




## Latest integration verification — branch-head CI (2026-12-29)

- Integration branch head: `6edc8c01bdbcebddd5f0eade8a66c73615f69a42`.
- Post-merge run #1183 / ID `52418420792` on the PR #87 merge commit was cancelled by the branch update. It is not treated as a test failure or as a pass.
- Branch-head run #1184 / ID `52418482648` on the exact integration head completed successfully: fast validation job `162148189347` passed unit tests and the zero-retention source guard; Android 16 emulator job `162149382818` passed; milestone APK job `162152768992` was skipped because this was a documentation checkpoint.
- Android test artifact: ID `18101922515`, size 234,854 bytes, GitHub digest `sha256:887986962c53ce6401295f64d45f951f938acbc47e072b73a9b84ee11e3b9389`. The artifact is present and unexpired; this record does not claim a local download or checksum verification.

## Verified — OCR language invariants and archive buffer retirement (2026-12-29)

- PR #87 merged into `improve/irisora-overlay-polish` as `bf22fdce61719042e6b4218ab4c4ba10e84eb245`.
- Generated OCR invariants cover 1,000 confidence-candidate samples with permutation invariance, 1,000 page-consensus samples, 500 minority-disagreement cases, 1,000 script-precedence samples, and 500 cancellation/fallback cases. Han-only input remains classified as Chinese by script evidence, while non-script punctuation/numeric input remains unknown; mixed script precedence is explicit.
- Archive cleanup now zeroes indexing/decompression scratch buffers on all exits and selected page output buffers on read failure, coroutine cancellation, or a later-entry failure after the selected page was read. Three regression tests inspect the abandoned buffers using deterministic sentinel-filled allocations.
- Push workflow #1179 / run ID `52334956650` on PR head `a2adc59e31e2c2cb8131f406138ec86f550438c3`: terminal success. Fast validation job `161869031002` passed; Android 16 emulator job `161870445796` passed; 45/45 instrumentation tests, 0 failures/errors/skips. APK job `161874524190` skipped because this is a test/resource-cleanup batch.
- Test report artifact `18068870294`, GitHub SHA-256 `3cf9f6aee6810241976dc7bf3a6aacb088883f036e2cf8f2587e25328a59a0d7`. No APK was produced by #1179.
- Physical-device archive memory/cancellation behavior and real-world multilingual OCR accuracy remain unverified; emulator/JVM tests do not satisfy those gates.


## Integration checkpoint — vertical CJK wrapping verified (2026-12-31)

- Integration branch: `improve/irisora-overlay-polish`; verified source HEAD: `203fc8e88210619e1c394c503151a78994340719`.
- Long vertical CJK dialogue now flows into multiple top-to-bottom, right-to-left columns in the floating overlay and Image Translation Studio. Grapheme clusters are kept intact; the studio preview forces an LTR container direction so RTL system locale settings do not reverse column placement.
- Regression coverage: four new `VerticalTextLayoutPolicyTest` cases plus updated `TextRegionLayoutPolicyTest` asserts multi-column continuation and width fit.
- Run #1245 / ID `52923114290` completed successfully on the exact source HEAD: fast validation and zero-retention guard passed; Android 16 emulator instrumentation passed 45/45 (0 failures, 0 errors, 0 skipped). Report artifact `18312013564`, ZIP SHA-256 `381af36cfacf854b876781b57659eb4547a4f92cf8381f3ca2dbe41f231e599a`; downloaded archive checksum matched GitHub and ZIP integrity passed.
- Run #1245 milestone APK job `163852108734` was skipped because this code/test commit did not request an APK. The next documentation checkpoint must trigger a fresh milestone build before any current-branch APK is claimed.
- Remaining release gates: textured-artwork inpainting (gradient reconstruction and conservative transparent fallback are not inpainting), Japanese kinsoku/transformed punctuation and older-API/physical-device vertical typography checks, physical-device MediaProjection/OEM/IME/TalkBack/performance validation, and production signing.


## Integration checkpoint — mixed-script vertical orientation verified (2027-01-01)

- Branch: `improve/irisora-overlay-polish`; verified code head: `2b29fc8e96cc92dc4c8c81855d7f28328315ee0e`.
- Implemented grapheme-cluster-aware UAX #50 vertical orientation in both the floating translation overlay and Image Translation Studio. Adjacent rotated Latin/digit clusters are grouped into sideways runs; Han, Kana, Hangul, punctuation, and emoji follow the Unicode vertical-orientation property on Android 10+.
- Android 7–9 use a conservative local script/range fallback. This fallback is implemented but not yet verified on an Android 7–9 physical device.
- Regression coverage includes grouped Latin runs, enclosing-mark clusters, whole-run column packing, whitespace preservation, and Android ICU checks for Han upright / Latin sideways.
- Push workflow #1247 / run ID `52928840976` failed Kotlin compilation because the enclosing-mark constant needed Byte-to-Int conversion and the Studio file lacked a `VerticalTextRun` import. The errors were corrected in commit `2b29fc8e96cc92dc4c8c81855d7f28328315ee0e`.
- Push workflow #1248 / run ID `52929200386` completed successfully on the exact code head:
  - Fast validation job `163867600270`: Gradle JVM unit tests passed; zero-retention guard passed.
  - Guard evidence: 67 production Kotlin files scanned, 21 reviewed settings keys; no prohibited page-content persistence or logging APIs.
  - Android 16 instrumentation job `163868541299`: 47 tests, 0 failures, 0 errors, 0 skipped. Both `VerticalTextOrientationInstrumentationTest` cases passed.
  - Test artifact `18315630941`, 265,626 bytes; GitHub digest `sha256:a1fb17f4cf10eee3af2c7f6eeb69a4bdc76b66d7b6043319da28feefa32c22b3`. Downloaded archive SHA-256 matched GitHub; `unzip -t` reported no errors.
  - Milestone APK job `163871770613` was skipped on this code/test commit. The latest previously verified APK from run #1246 predates mixed-script orientation and is not the current candidate.
- Next: trigger the milestone APK build from a documentation checkpoint, verify the current ARM64 artifact (archive digest, APK SHA-256, ZIP integrity, native ABI), then continue with Japanese kinsoku wrapping and transformed punctuation validation.


## Japanese kinsoku — adaptive horizontal preview recovery (2027-01-01)
- [ ] When Studio's horizontal preview is constrained enough that the platform paragraph engine still emits a prohibited Japanese line boundary, reduce the preview font in bounded 0.5sp steps (minimum 4.5sp) and re-layout before displaying the result.
- [x] Add pure policy tests for line-level kinsoku detection and an Android Compose instrumentation regression using a deliberately narrow 56dp preview; verified in workflow #1252 (Android 16 instrumentation 50/50).
- Acceptance: no rendered line starts with prohibited closing punctuation/small kana or ends with an opening bracket; text remains grapheme-safe; font fitting terminates at the existing 4.5sp floor; ordinary fitting behavior is unchanged.
- Verification: JVM unit tests, zero-retention source guard, Android 16 Compose instrumentation, then a fresh milestone APK after the corrected branch head is green.
