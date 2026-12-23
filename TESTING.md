# IRISORA Android test guide

## Fast validation

```bash
gradle testDebugUnitTest --no-daemon
gradle assembleDebugAndroidTest --no-daemon
```

The first command runs pure Kotlin/JVM regression tests. The second compiles and packages Android instrumentation tests without requiring a connected device.

## Multilingual OCR fixtures

```bash
gradle connectedDebugAndroidTest --no-daemon
```

Connect an Android device or start an emulator first. The instrumentation suite renders Spanish/Latin, Korean/Hangul, Japanese/Kana, and Chinese/Han text into temporary in-memory bitmaps and runs the real ML Kit recognizers. The Chinese Han-only fixture calls ML Kit's Chinese recognizer directly because Han characters overlap with Japanese. Tests do not read, save, upload, or retain comic pages or OCR output.

GitHub Actions executes these fixtures on an Android 14 (API 34) Google APIs x86_64 emulator. The Compose accessibility fixture verifies that Image Translation Studio status messages are exposed as polite live-region announcements; PR #37 run #572 passed this assertion on the Android 14 emulator. The same instrumentation suite also verifies overlay grapheme wrapping for combining marks, emoji ZWJ families, regional-indicator flags, variation selectors, skin-tone modifiers, and supplementary Han characters. The workflow enables KVM when available and allows the emulator's software CPU fallback when it is not. Connected-test reports are uploaded for diagnosis. This verifies the configured emulator environment only; physical-device OCR accuracy, vendor-specific behavior, and TalkBack still require separate device testing.

### Overlay scan-result accessibility (physical device)

Use TalkBack on a physical Android device and trigger each no-overlay outcome without using private comic content:

- No readable OCR text: focus the floating IRISORA button and verify TalkBack announces that no readable text was detected and suggests a sharper image, a larger scan area, or Full OCR mode.
- Online translation unavailable after text was detected: verify TalkBack announces that text was detected, online translation was unavailable, and suggests checking the connection and target language.
- Offline translation unavailable after text was detected: verify TalkBack announces that no offline translation was produced and points to the source-language model in Settings.
- Verify each state is announced after the button's content description changes, and that activating the floating button starts a new scan.
- Confirm the visible toast and accessible button description agree, do not expose OCR text, and do not persist the scan result.

Record device model, Android version, TalkBack version, and the exact state tested. JVM policy tests and emulator OCR fixtures do not establish physical TalkBack behavior.

## Lazy language-identification lifecycle

- Verify constructing the offline and online translation managers does not instantiate an ML Kit Language Identifier.
- Verify the first ambiguous/Latin text request creates exactly one shared identifier and concurrent calls share the same client.
- Verify distinctive Japanese/Korean text handled by script detection does not allocate the identifier in the offline path.
- Verify closing a manager before first use creates no client; closing during an active identification call defers native close until its lease is released.
- Verify new calls after close are rejected and no resource is recreated.

## Gemini request and response bounds

- Verify Gemini serialized request bodies larger than 128 KiB are rejected before an HTTP request is started.
- Verify Gemini response reads stop at 128 KiB and malformed/oversized provider responses fail safely.
- Verify MyMemory remains capped to 450 UTF-8 bytes per query and 32 KiB per response.
- Test cancellation during network IO and confirm the active connection is disconnected when the session ends.

## Online translation resource-bound tests

JVM tests cover incremental UTF-8 chunk splitting (including CJK text and supplementary emoji code points) and bounded UTF-8 response reading. The MyMemory request path must keep the 450-byte query safety margin, a strict response-size cap, a small concurrency limit, cancellable timeouts, and explicit session consent. Test HTTP 429/5xx, timeouts, cancellation, malformed JSON, empty translations, and oversized responses before changing retry or provider-fallback behavior. Provider availability and quota are external and must not be represented as guaranteed.

## Offline model catalog and low-resource installation tests

- Check that the language picker contains only the intersection of supported OCR script languages and ML Kit's available translation codes.
- Verify regional source-language tags (for example, `fr-FR` and `zh-Hans`) normalize correctly; Filipino's OCR alias `fil` maps to `tl`; unsupported scripts, unknown codes, and the current target language are excluded.
- Verify model inventory uses one downloaded-model query and propagates coroutine cancellation.
- Verify model installs happen only after explicit user action and require Wi-Fi; no automatic download, online consent, or provider fallback is initiated.
- Remove a selected model, disable networking, and verify translation reports the model as unavailable without starting online translation.
- On physical devices, record actual download sizes, installed storage, first-translation latency, warm latency, and peak memory. Do not infer download size from generic estimates or emulator observations.

## Fast OCR working-resolution policy

- Verify images below 1,920 pixels on the longest edge are not upscaled or copied for Fast OCR.
- Verify larger portrait and landscape images are scaled to a maximum 1,920-pixel edge in Fast mode, while Full mode uses source resolution.
- Verify OCR bounding boxes are mapped back to source pixels using outward rounding and clamped to original bounds before overlay offsets are applied.
- Verify the same policy is used by the floating overlay and Image Translation Studio.
- Verify temporary scaled bitmaps are recycled after OCR and on cancellation, exceptions, and out-of-memory errors. Confirm source image ownership and zero-retention behavior remain unchanged.
- On low-end physical devices, measure OCR accuracy, cold/warm latency, CPU, and peak Java/native memory for original versus Fast working resolution. Do not infer measured gains from smaller pixel counts alone.

## Lazy OCR client lifecycle and Fast mode

- Verify manager construction does not eagerly instantiate all recognizers.
- Verify recognizer requests are limited to two in flight and clients are closed only after all active leases are released.
- In Fast mode, verify distinctive Japanese/Korean detection retires unused script clients; changed/mixed-script fallback must recreate the needed recognizers without missing text.
- Verify Chinese and unknown/ambiguous scripts retain full recognizer coverage, and Full mode continues to run all four recognizers.
- Verify new installs default to Fast while saved Full and legacy balanced/quality values remain Full. Confirm the floating overlay and Image Translation Studio both honor the same saved setting.
- Profile cold/warm scan latency, CPU time, peak Java/native memory, and battery on representative low-end physical devices. Do not claim a performance gain without before/after device measurements.

## ZIP/CBZ archive reader validation

- JVM fixtures build ZIP archives in memory and test ordered page metadata, JPEG/PNG/WebP signature matching, directory/metadata filtering, duplicate entry names, invalid MIME/extension combinations, and page extraction by entry ordinal.
- Resource-limit tests cover compressed archive size (including central directory and trailing data), total entry count, image page count, entry-name length, per-entry expanded bytes, and total expanded bytes. Limits are applied to entries both before and after the selected page.
- Page indexing must not retain image byte arrays or write extracted paths. Reading a page may allocate only one bounded byte array for that selected page.
- Archive indexing and on-demand page reads wrap the provider stream in a coroutine-cancellation-aware reader. Canceling the active session must stop subsequent compressed/expanded stream reads at the next read boundary; JVM tests cover both single-byte and buffered reads.
- Android 14 run #933 / ID `50994116303` on archive commit `77f6e6b75d32cef62c3170c68c5658e6491ffaee`: **success** — 23 instrumentation cases passed across OCR, overlay text, studio, and home UI; 0 failures, 0 errors, 0 skipped. `ComicArchiveInMemoryDecodeTest` passed its bounded in-memory PNG decode case.
- Android 14 run #936 / ID `50995606281` on archive head `9305df21f8fc98a360754f65d7c0c4ba3f27b93e`: **success** — all 23 instrumentation cases passed again, including the bounded in-memory archive decode case; 0 failures, 0 errors, 0 skipped. Fast JVM tests include `ComicArchiveCancellationInputStreamTest`, covering cancellation before single-byte and buffered reads.
- Manual picker, previous/next navigation, cancellation during a large real archive, large-bitmap memory, and low-end physical-device profiling remain release checks.
- The Android 14 in-memory decode test verifies bounded encoded-page-to-Bitmap decoding. It does not exercise the document picker, URI lifecycle, Previous/Next navigation, cancellation during a large provider read, or low-end device memory; those require separate integration and physical-device tests before release.
- `consumeAndClearArchivePageBytes` is the only production ownership boundary for a selected page's encoded byte array. JVM tests assert the same array is zeroed after success, a decoder exception, and coroutine cancellation.
- Android 14 fake-provider tests exercise the real archive index/decode flow, verify a PNG page is decoded and ownership is transferred, reject signature-valid but undecodable page bytes without invoking the owner, and cancel after bitmap registration but before dispatcher delivery. The test owner must recycle an undelivered bitmap.
- The provider stores only synthetic ZIP bytes, clones the stream payload into a bounded pipe writer, and zeroes its copy on reset/writer completion. Do not add real comic content to these fixtures.
- Existing cancellation-aware ZIP stream tests cover cancellation before single-byte and buffered reads. Physical provider behavior and low-end-device large-archive memory/performance remain separate checks.

## Privacy boundary

Fixtures are generated in memory. Do not add real user comic pages, OCR text, or private translation data to test resources, logs, screenshots, or CI artifacts.

## OCR language-identification and replacement tests

- Build a temporary page sample from multiple OCR regions, capped at 200 characters to match ML Kit's input limit; confirm no page content is persisted or logged.
- Verify short Latin regions use page context while longer lines may use independent detection.
- Verify Kana/Hangul/Han evidence overrides an incorrect statistical `en` result; Han-only remains ambiguous and follows the current Chinese fallback.
- Verify Filipino `fil` and regional tags normalize to provider code `tl`; `und` and script-only tags are rejected.
- JVM policy tests verify target-script text wins over Latin noise across Kana/Hangul/Han/Devanagari, a confidence margin of at least 0.06 selects the stronger same-script candidate, and close/missing-confidence cases fall back to longer compact text with stable first-candidate ties. Verify line confidence is preserved and selected text does not lose script consistency.
- Verify replacement patches expand only modestly, do not cross neighboring OCR boxes, stay within view bounds, and clip translated text inside the replacement region.
- Run Android 14 OCR fixtures plus real manga/webtoon samples that cover small fonts, vertical Japanese text, curved/rotated text, gradients, speech-bubble outlines, and multiple adjacent bubbles. Physical-device accuracy remains a release gate.

## Confidence-aware language identification

- Test candidate lists where top language confidence is high and clearly separated, close (for example en 0.52 vs fr 0.44), below threshold, or undetermined.
- Verify ambiguous scores return no automatic language result and the UI communicates uncertainty instead of showing English.
- Verify Kana and Hangul remain definitive Japanese/Korean signals while Han-only text is left to confidence-aware identification.
- Verify language candidate processing remains in memory, uses bounded page samples, propagates cancellation, and does not persist or log page text.


## Long-page tiled OCR

- Long portrait/landscape comic strips preserve the short-edge lettering scale in Fast mode rather than shrinking the complete strip to one 1,920-pixel bitmap.
- OCR processes oversized pages sequentially as 2,560-pixel tiles with 256-pixel overlap, restores detections to original page coordinates, and merges duplicate detections across tile seams.
- Temporary tile bitmaps are recycled after each tile. The original page remains session-owned and follows the existing zero-retention cleanup path.
- JVM tests cover tile grids, overlap, and bounds; an Android 14 fixture checks OCR at the top and bottom of a generated 4,000-pixel page.
- Physical-device memory, speed, and accuracy measurements remain outstanding; emulator validation is not represented as a physical-device benchmark.


## Minimal home and information placement

- Verify the launch screen contains only IRISORA branding, the Offline/Online switch, Fast/Full selector, Start Overlay, Scan Area, and Translate an Image actions.
- Verify privacy, no-history, online-provider handling, supported-language and permission explanations are present in Settings/About rather than repeated on launch.
- Verify choosing Online does not grant network consent; Start Overlay must still show the per-session approval prompt before OCR text can be sent.
- Verify mode and performance choices remain persisted and that the three primary actions retain their prior navigation and behavior.
- Android 14 instrumentation (PR #47 / run #767): `MinimalHomeScreenTest.homeShowsOnlyPrimaryControlsAndModeSelectors` and `privacyAndAboutExplanationsAreAvailableInSettings` both passed.
- The same Android 14 run passed all 16 instrumentation tests: 0 failures, 0 errors, 0 skipped.


## MediaProjection lifecycle smoke test (physical device)

Run this checklist on Android 14 and, where available, Android 15 QPR1 or newer. Use a disposable test session; do not capture or retain personal content.

- Start the overlay after granting screen-capture consent. Confirm the foreground notification and floating control appear.
- Stop from IRISORA's close control. Confirm the floating control, translation overlay, area selector, and ongoing notification disappear.
- Start a new session and stop it from the system screen-sharing status chip (Android 15 QPR1+). Confirm the same cleanup occurs and the app returns to its inactive state.
- Start another session, lock the device, then unlock it. Confirm the system-stopped projection does not leave an overlay or notification behind.
- Rotate the device during an active session. On Android 14+, also select an app window and resize that window where the device supports it. Confirm capture remains aligned and no stale black/letterboxed frame persists.
- Immediately start a fresh session after each stop. Confirm a new system consent flow is required and the previous projection token is not reused.
- Start a long scan, then stop projection from the system chip or lock the device while OCR/translation is still running. Confirm the scan is cancelled before capture teardown, no late translation overlay appears, and any cancellable online request is disconnected.
- Repeat start/stop several times. Confirm there is never more than one floating control or active notification.

Record device model, Android version/build, stop mechanism, and observed result. Emulator instrumentation and successful compilation do not replace these checks.


## Multilingual page-language identification

- Page context uses up to six independent OCR-region samples, evenly distributed across reading order; it does not concatenate multiple dialogue regions into one language-identification input.
- A page hint requires at least two confident region estimates, at least 16 letters in total, and unanimous language agreement. Regions with 8 or fewer letters require at least 0.85 top confidence; longer regions use the 0.25 threshold with a 0.05 confidence margin. Tags that cannot normalize to a language supported by that translation path are excluded from voting. A confident disagreement returns no page hint so short lines are not assigned the dominant language of a mixed-language page.
- Han-dominant regions remain ambiguous unless Kana/Hangul identifies Japanese/Korean; a region containing both Kana and Hangul does not force either language.
- Android 14 fixtures exercise Spanish, Filipino, Indonesian, French, Hindi, Japanese, mixed Spanish/French, mixed Japanese/Spanish, and Han-only ambiguity through both offline and online managers.
- Physical multilingual-comic pages, OCR region ordering, low-end-device latency, and language-ID accuracy remain separate manual/benchmark work.


## SAF folder provider instrumentation

- The Android instrumentation suite registers a test-only ContentProvider fixture and exercises the real ContentResolver query/cancellation boundary used by session-only local-folder browsing.
- Coverage includes root display-name lookup, null root/child cursors, provider exceptions, missing required columns, nested document IDs, cancellation-signal propagation, and confirmation that no persisted URI permission grant is created.
- The listing boundary is explicit: exactly 500 provider rows returns 500 entries with `isTruncated == false`; 501 rows returns the first 500 entries with `isTruncated == true`. The studio displays this truncation state and allows users to open a listed subfolder to narrow the result.
- Run with `gradle connectedDebugAndroidTest --no-daemon` on Android 14 or a supported device. The fake provider validates the app's provider-query contract; it does not replace testing third-party document providers, removable storage, cloud-backed folders, or OEM-specific DocumentsUI behavior on physical devices.
- Keep test rows synthetic. Never place user comic pages, OCR text, or private folder metadata in test fixtures, logs, or uploaded reports.

## Image-session importer ownership and cancellation

- Android 14 instrumentation uses a Java-only test ContentProvider that streams generated PNG bytes through a pipe; fixture bytes are transferred over provider IPC and cleared after configuration.
- Verify successful decode invokes the ownership callback with the exact live bitmap returned to the caller; the test owner recycles it after use.
- Verify a PNG without EXIF orientation metadata falls back to normal orientation, non-image MIME types are rejected before ownership transfer, and an exception thrown by the ownership callback recycles the decoded bitmap.
- Verify cancellation after the callback registers the bitmap but before the withContext dispatcher result is delivered leaves the registered pending owner responsible for retiring the undelivered bitmap.
- These fixtures are generated in memory. They do not use a real user image, persist a URI grant, write a file, or retain image bytes after provider configuration.
- This emulator coverage verifies the importer boundary and pending-owner cleanup pattern; real picker behavior and OEM content providers still require physical-device testing.
