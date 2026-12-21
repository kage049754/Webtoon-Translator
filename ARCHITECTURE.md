# IRISORA Architecture and Data Flows

This document describes the implementation currently present in the Android app. It is not a claim that every planned roadmap feature exists.

## Platform and build

- Android application written in Kotlin with Jetpack Compose and Material 3.
- Minimum Android version: API 24. Compile/target SDK: 34.
- Java/Kotlin bytecode target: 17.
- Main libraries: AndroidX Activity/Core/Lifecycle, Preferences DataStore, Kotlin coroutines, and Google ML Kit.
- The app has one launcher activity (`MainActivity`) and one non-exported foreground service (`OverlayService`).

## Main components

| Component | Responsibility |
|---|---|
| `MainActivity` / `MainScreen` | Settings and consent UI; requests overlay, notification, and screen-capture permissions; starts the overlay service. |
| `OverlayService` | Owns the floating control, scan-area selection, translation session state, foreground notification, and visible translated overlay. |
| `ScreenCaptureManager` | Creates a MediaProjection virtual display and ImageReader, tracks default-display rotation/density and Android 14 captured-app-window size changes, then copies one current frame into a bitmap for OCR. |
| `TextRecognitionManager` | Lazily creates ML Kit Latin, Korean, Japanese, and Chinese recognizers through a two-request concurrency gate; Fast mode retires unneeded Japanese/Korean clients after script detection and recreates them only when fallback requires them. |
| `TranslationManager` | Uses distinctive-script detection first, lazily creates ML Kit language identification only when needed for ambiguous/Latin text, then uses installed on-device translation models. |
| `OfflineLanguageModelManager` | Lists, installs, and removes supported ML Kit source-language model packs. |
| `OnlineTranslationManager` | Lazily creates ML Kit language identification when online translation is used and submits bounded UTF-8 OCR chunks to the keyless MyMemory endpoint with bounded response reads. |
| `GeminiTranslationManager` | Submits bounded OCR text blocks to the configured Gemini model and parses ID-matched translations. |
| `SettingsDataStore` | Persists app configuration and scan-area coordinates; the Gemini key is encrypted before storage. |
| `SecureApiKeyStore` | Encrypts the Gemini API key using AES-256-GCM with a non-exportable Android Keystore key. |

## Permission and session startup flow

1. The user chooses offline or online mode in the app. A saved online-mode preference does not grant upload consent.
2. Starting the overlay requests Android's display-over-other-apps permission if it is not already granted.
3. On Android 13 and later, the app requests notification permission.
4. The app launches Android's MediaProjection consent screen. A successful result is passed to the non-exported `OverlayService`.
5. The service enters foreground mode with the media-projection service type on Android 10 and later, registers projection callbacks, creates the capture pipeline, and only then exposes the ready-to-scan control. Duplicate start commands are rejected while a projection/capture session is active.
6. If online mode was selected, the app first displays a session-specific disclosure and requires the user to select **Allow for this session**. The consent bit is passed to the service as an intent extra and is not persisted as authorization.

Declared permissions:
- `SYSTEM_ALERT_WINDOW`: floating overlay.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION`: foreground capture service.
- `POST_NOTIFICATIONS`: foreground-service notification on Android versions that require it.
- `INTERNET`: optional online translation providers.

The manifest sets `allowBackup=false` and `usesCleartextTraffic=false`. The overlay service is not exported.

## Translation data flow

### Offline path

1. `ScreenCaptureManager` captures a frame into memory.
2. `TextRecognitionManager` runs the selected ML Kit recognizers and fallback recognizers when policy requires them.
3. OCR blocks are sanitized, deduplicated, merged, and sorted.
4. `TranslationManager` identifies the source language and checks that the required model is installed before translating on-device.
5. Translated blocks are displayed in the active overlay session.

Offline model packs are downloaded only when the user explicitly installs them from settings; installation currently requires Wi-Fi to avoid unexpected mobile-data usage. The available language catalog intersects ML Kit translation language codes with the scripts supported by the app's current OCR stack: the evaluated Latin-script set plus Chinese, Japanese, and Korean for English output. The Settings screen retrieves the downloaded-model inventory in one model-manager query instead of checking each language serially. Missing models do not trigger automatic downloads or online fallback. Model files are app-managed model resources, not comic-page content; their storage use must remain visible and they must remain removable.

### Online path

1. The same screen-capture and OCR stages run locally.
2. `TranslationModePolicy` resolves the requested mode to online only when the current session carries explicit approval; otherwise it resolves to offline.
3. OCR text—not the captured screenshot—is sent to the selected provider.
4. Gemini requests are bounded to at most 20 OCR blocks and a 128 KiB serialized request body; response reads are capped at 128 KiB. The keyless MyMemory path chunks text below its documented query byte limit and caps each response at 32 KiB. The consent disclosure warns that MyMemory may also receive text if Gemini returns an unusable result.
5. Provider-side processing and retention are governed by the provider's terms. IRISORA does not claim control over provider retention.

Online requests use HTTPS endpoints. Do not add image uploads, background uploads, or implicit fallback providers without updating the consent disclosure and tests.

## Persistent data boundary

The Preferences DataStore named `wt_settings` currently stores configuration values such as:
- Theme, overlay opacity, font family/style/scale, background style, always-on-top, and auto-hide settings.
- Translation mode, OCR performance mode, online target language, and online provider selection.
- Scan mode and saved scan-area coordinates.
- The Gemini API key as encrypted ciphertext.

The API key is encrypted with AES/GCM/NoPadding using a 256-bit Android Keystore key. A migration path converts a legacy plaintext value when the settings screen starts. The plaintext key is exposed to the translation manager only when needed.

The application contract is **zero-retention for comic content by default**:
- Captures, imported page content, OCR text, translations, and intermediate page artifacts must remain session-scoped.
- Do not add content to DataStore, databases, files, app cache, logs, analytics, backups, gallery, history, or cloud storage.
- Release bitmaps, ImageReader buffers, recognizers, translators, and provider resources on completion, cancellation, failure, projection stop, service destruction, and startup recovery where applicable.
- Do not add persistent translation history, resumable batch queues, saved glossaries, or per-page metadata.

This boundary is a design and source-review requirement. Static source guards do not prove the behavior of every SDK, Android process-death path, or remote provider.

## Lifecycle and resource ownership

- `OverlayService` owns `ScreenCaptureManager` and the active `MediaProjection`.
- `ScreenCaptureManager` owns its `VirtualDisplay` and `ImageReader`; capture closes the acquired `Image` and recycles temporary padded bitmaps in a `finally` path. Default-display changes and Android 14 onCapturedContentResize events resize the existing virtual display and replace its surface/reader together; a failed reconfiguration rolls back to the previous surface.
- Projection stop and service destruction must be safe if they race. Cleanup should clear references before calling platform release methods and attempt each resource independently so one exception cannot skip the rest.
- OCR and translation managers own ML Kit clients and must be closed when the service is destroyed.
- Coroutine cancellation must propagate; it must not be converted into an ordinary empty OCR/capture result.
- OCR recognizer work is bounded to two concurrent ML Kit requests. Recognizer clients are created lazily, and Fast mode releases unused Japanese/Korean clients after distinctive script detection; Full coverage remains selectable. Both the floating overlay and Image Translation Studio read the same saved Fast/Full setting. In Fast mode, images larger than 1,920 pixels on the longest edge are downscaled only for the temporary OCR working bitmap; OCR boxes are mapped back to the untouched full-resolution source for overlays and color sampling. Full mode keeps source resolution. New installations default to Fast. These changes are intended to avoid unnecessary native allocations and work, but actual latency and memory improvements remain unmeasured until physical-device profiling.
- The overlay uses a dedicated area-selection state, rejects repeated starts/selection callbacks, and opens the selector without allocating a screenshot that would immediately be discarded.

## Current limitations and verification gaps

- The image translation studio, local comic reader, and ephemeral batch workflow are roadmap items, not implemented features.
- The current app is an overlay-first translator; it does not yet provide a general image-import pipeline.
- Default-display rotation/density and Android 14 app-window resize handling are implemented and unit-tested, but physical rotation/app-window capture, foldables, overlay clipping, and device-specific behavior still require runtime validation.
- Static zero-retention checks do not replace runtime inspection of SDK-internal storage, crash/process-death recovery, or provider-side retention.
- No physical-device verification should be claimed without a recorded device test.

Update this document whenever permissions, data flows, persistent keys, provider behavior, or resource ownership changes.

## OCR language identification and overlay replacement

- Text is recognized by the installed ML Kit script recognizers; duplicate overlapping lines prefer script-consistent output and higher line confidence when available.
- Source language is inferred from a bounded page sample (maximum 200 characters) so short speech bubbles can borrow context. Distinctive Kana, Hangul, and Han script signals take priority over statistical language identification.
- Latin snippets with fewer than 24 letters can use a page-level language hint; longer snippets may be identified independently. Filipino's `fil` language tag is normalized to the provider's `tl` code.
- Translated replacement patches may expand modestly around the OCR region for readability, but their growth is constrained by neighboring recognized text regions and the view bounds. Text drawing is clipped to the replacement patch.
- OCR page text and language samples remain transient in memory for the active scan/session; they are not written to logs, history, files, or network in offline mode.

## Confidence-aware source-language identification

- Page samples use ML Kit's possible-language confidence distribution, not only its single most-likely label. A candidate is accepted only when its confidence and margin over the next candidate meet the app's thresholds.
- Close English/non-English candidates remain undetermined; they are not silently converted to English.
- Kana and Hangul remain decisive Japanese/Korean signals. Han-only text remains ambiguous between Japanese kanji and Chinese Han and is resolved through statistical language confidence rather than an automatic Chinese assumption.


## Long-page tiled OCR

- Long portrait/landscape comic strips preserve the short-edge lettering scale in Fast mode rather than shrinking the complete strip to one 1,920-pixel bitmap.
- OCR processes oversized pages sequentially as 2,560-pixel tiles with 256-pixel overlap, restores detections to original page coordinates, and merges duplicate detections across tile seams.
- Temporary tile bitmaps are recycled after each tile. The original page remains session-owned and follows the existing zero-retention cleanup path.
- JVM tests cover tile grids, overlap, and bounds; an Android 14 fixture checks OCR at the top and bottom of a generated 4,000-pixel page.
- Physical-device memory, speed, and accuracy measurements remain outstanding; emulator validation is not represented as a physical-device benchmark.

## Source-language controls and adaptive image import

- Automatic language detection remains the default. Users may choose a supported source language in Settings for the floating screen scanner; Image Translation Studio provides a separate session-only source-language override.
- The source-language preference stores only a short language code (or `auto`), never OCR text, screenshots, page images, or translations.
- Offline and online overlay translation, including Gemini requests, receive the selected source language so an incorrect English guess does not override a user choice.
- Image imports use performance-mode and low-RAM-aware decode budgets before bitmap allocation. Long comic pages use the long-edge/pixel-budget strategy so they retain text scale for the overlapping OCR tile pipeline.
