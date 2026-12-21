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
- This does not validate the Android picker, large decoded bitmaps, multi-page session behavior, or low-end device memory. These require separate integration and physical-device tests before release.

## Privacy boundary

Fixtures are generated in memory. Do not add real user comic pages, OCR text, or private translation data to test resources, logs, screenshots, or CI artifacts.


## Adaptive image import memory budgets

- Verify standard Fast imports use a 3,072-pixel longest-edge/9 MP decode budget and standard Full imports retain the 4,096-pixel/16 MP budget.
- Verify Android low-RAM Fast imports use 2,400 pixels/6 MP and low-RAM Full uses 3,072 pixels/9 MP.
- Verify mode-specific `inSampleSize` is applied before BitmapFactory allocates the decoded page and that common 1,080 × 2,400 low-RAM Fast pages remain unsampled.
- Verify the imported image still receives EXIF orientation handling, is held only in the active session, and is recycled on cancel, replacement, session close, and decode failure.
- Test an input large enough to exceed the selected memory budget and verify the UI displays a recoverable error instead of persisting the source or crashing.
- On representative low-end physical devices, measure import latency, peak Java/native memory, preview quality, OCR accuracy, and battery impact before making a performance claim.

