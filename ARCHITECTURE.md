# IRISORA Architecture and Data Flows

This document describes the implementation present on the active Android development branch. It distinguishes implemented behavior from physical-device and product-level verification that remains outstanding.

## Platform and build

- Android application written in Kotlin with Jetpack Compose and Material 3.
- Minimum Android version: API 24.
- Compile SDK and target SDK: API 36 (Android 16).
- Java/Kotlin bytecode target: 17.
- Build toolchain: Android Gradle Plugin 8.9.1, Kotlin 2.2.21, Compose compiler plugin 2.2.21, and Gradle 8.11.1 in CI.
- Main libraries: AndroidX Activity/Core/Lifecycle, Preferences DataStore, Kotlin coroutines, AndroidX Compose, and Google ML Kit.
- The app has one launcher activity (`MainActivity`) and one non-exported foreground service (`OverlayService`).

## Main components

| Component | Responsibility |
|---|---|
| `MainActivity` / `MainScreen` | Minimal monochrome home UI; settings and provider disclosure; requests overlay and MediaProjection permission; requires a separate per-session approval before starting an online overlay session. Notification permission is optional and can be managed through Settings. |
| `OverlayService` | Owns the floating control, scan-area selection, overlay translation session, foreground-service lifecycle, and visible translated overlay. |
| `ScreenCaptureManager` | Owns MediaProjection capture resources, ImageReader and VirtualDisplay; tracks display geometry and captured-content resize callbacks; copies the current frame into a bounded in-memory bitmap. |
| `TextRecognitionManager` | Lazily creates ML Kit Latin, Korean, Japanese, Chinese, and Devanagari recognizers; applies bounded concurrency, script-aware selection, tiled OCR for long pages, deduplication, region segmentation, and reading order. |
| `TranslationManager` | Uses distinctive script evidence and confidence-aware page/region language identification, checks installed on-device models, and translates locally. |
| `OfflineLanguageModelManager` | Lists, installs, and removes supported ML Kit source-language model packs after explicit user action. |
| `OnlineTranslationManager` | Sends bounded UTF-8 OCR text to the MyMemory provider over HTTPS; request connections are cancellable and response reads are size-limited. |
| `GeminiTranslationManager` | Optional Gemini text provider. Uses a user-provided key stored encrypted by Android Keystore, bounds request and response sizes, and maps results to request IDs. |
| `ImageTranslationStudioDialog` | Session-only single-image, ZIP/CBZ archive, and local-folder translation workflow. Supports bounded image import, archive indexing, folder navigation, page navigation, OCR correction, crop, zoom/pan, per-bubble retranslation, terminology overrides, and ephemeral batch progress. |
| `ComicArchiveSessionImporter` / `ComicArchiveZipReader` | Index supported ZIP/CBZ image entries without extraction; apply archive and expansion limits; read only the selected page into memory. |
| `ImageSessionImporter` / `LocalFolderSessionImporter` | Decode one selected image to a bounded bitmap or enumerate supported SAF folder entries. Folder access and image bytes remain scoped to the active studio session; no persistable URI grant is taken. |
| `SettingsDataStore` | Persists configuration only: appearance, OCR mode, language/provider selection, scan-area preferences, and encrypted API-key ciphertext. |
| `SecureApiKeyStore` | Encrypts the optional Gemini API key using AES-256-GCM with a non-exportable Android Keystore key. |

## Permission and session startup flow

1. The user chooses Offline or Online mode. A saved Online preference is not upload consent.
2. Starting the floating overlay requests Android's Display over other apps permission if it is not already granted.
3. The app requests the required MediaProjection screen-capture consent.
4. If Online mode was selected, the app first shows a provider-specific disclosure and requires **Allow for this session**. The approval is passed in memory to the service and is not persisted as authorization.
5. The service promotes itself to a media-projection foreground service, registers projection callbacks, creates the capture pipeline, and only then exposes the ready-to-scan control. Duplicate start requests are rejected while a projection or capture session is active.
6. Notification permission is optional. Start Overlay does not request it as a prerequisite; the user can enable or manage notifications from Settings.

Declared permissions:
- `SYSTEM_ALERT_WINDOW`: floating overlay.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION`: foreground capture service.
- `POST_NOTIFICATIONS`: optional ongoing notification on Android versions that require notification permission.
- `INTERNET`: optional online translation providers.

The manifest sets `allowBackup=false`, `usesCleartextTraffic=false`, and `enableOnBackInvokedCallback=true`. The activity is resizeable and handles IME resizing. The overlay service is not exported.

## Floating overlay translation data flow

### Offline path

1. `ScreenCaptureManager` captures a frame into memory.
2. `TextRecognitionManager` runs the selected ML Kit script recognizers. Long portrait or landscape content is processed as overlapping bounded tiles; boxes are restored to source coordinates and duplicate seam detections are merged.
3. OCR blocks are sanitized, deduplicated, segmented, and ordered. Kana/Hangul/Devanagari and statistical language evidence are combined without silently turning ambiguous Han-only or mixed-language text into English.
4. `TranslationManager` checks that the source language is supported and the corresponding offline model is already installed.
5. Translated blocks are rendered over the original regions. Replacement patches are bounded by neighboring text and view edges. A confidence-aware gradient reconstruction is used for uniform/smooth bubble backgrounds; textured or uncertain artwork falls back conservatively rather than attempting destructive inpainting.
6. Capture frames, OCR blocks, language samples, and translations are released with the active scan/session.

Offline model packs are installed only after an explicit Settings action; installation currently requires Wi-Fi. The selectable offline source-language catalog intersects available ML Kit translation codes with the scripts supported by the OCR stack. Missing models do not trigger automatic downloads or online fallback. Downloaded model packs are app-managed translation resources, not user comic content; their storage use must remain visible and they must remain removable.

### Online path

1. The same local capture, OCR, segmentation, and language-identification stages run on-device.
2. `TranslationModePolicy` resolves the requested mode to Online only when the current overlay session carries explicit approval; otherwise it resolves to Offline.
3. Only recognized OCR text—not the captured screenshot—is sent to the selected provider.
4. The MyMemory path splits text into bounded UTF-8 requests and caps response reads. Gemini requests and responses are also size-bounded and use request identifiers to map translations.
5. Gemini overlay translation chunks page-ordered OCR regions into requests of at most 20 target items. Each chunk receives up to two immediately adjacent regions before and after it as reference-only context. Context blocks are not included in the chunk's output-ID list, so they are not translated twice. The confidence-gated page-language consensus is passed as the source-language hint when available.
6. The Gemini prompt uses neighboring dialogue to help resolve short replies, pronouns, omitted subjects, speaker voice, honorifics, names, and continuity. It explicitly forbids inventing unsupported story facts, reordering target IDs, or treating OCR/glossary text as instructions. If optional context makes the serialized request exceed the 128 KiB request cap, the context is removed and the target chunk is retried without it; a target payload that still exceeds the cap fails closed.
7. Provider-side processing and retention are governed by the provider's terms. IRISORA does not claim control over provider retention.

Online requests use HTTPS. Only OCR text is sent, and only after explicit approval for the active overlay session. Do not add screenshot uploads, background uploads, or implicit fallback providers without updating the consent disclosure and tests. The Image Translation Studio continues to use its on-device per-region translation path; this page-context enhancement currently applies to the Gemini online overlay only.

## Image Translation Studio data flow

The studio is a separate, session-only workflow and currently translates with installed on-device models:

1. The user selects a single image through Android Photo Picker, a ZIP/CBZ through the system document picker, or a local folder through the Storage Access Framework tree picker.
2. Image decoding is bounded by edge/pixel limits and keeps the decoded bitmap in memory. EXIF orientation is applied safely; cancellation, callback failures, and allocation failures retire owned bitmaps.
3. Archive indexing retains bounded page metadata only. It does not extract archive entries to disk or retain all page byte arrays. Only the selected archive page is read and decoded.
4. Folder browsing enumerates a bounded number of metadata entries, orders names naturally, supports nested directories, and does not call `takePersistableUriPermission`.
5. The studio recognizes text, fits translated text to OCR regions, and lets the user correct OCR text, crop the page, zoom/pan, adjust text layout, and retranslate an individual bubble. Preferred terminology overrides are session-only.
6. Sequential ZIP/CBZ batch translation exposes progress and cancellation. It decodes one page at a time and retires each page bitmap before advancing. Cancellation or session dismissal clears partial page results.
7. Closing the studio discards the active image, OCR text, edits, translations, archive/folder references, and other page-session state.

This is not a persistent library or a full reading-history product. There is no automatic save, export, bookmark, resumable queue, or history feature.

## Persistent data boundary

The Preferences DataStore named `wt_settings` stores configuration values only:
- Theme, overlay opacity, font family/style/scale, background style, always-on-top, and auto-hide settings.
- Translation mode, OCR performance mode, source-language override, online target language, and provider selection.
- Scan mode and saved scan-area coordinates.
- The Gemini API key as encrypted ciphertext.

The API key is encrypted with `AES/GCM/NoPadding` using a 256-bit Android Keystore key. Legacy plaintext values are migrated when settings load. The plaintext key is exposed to the provider manager only when needed.

The application contract is **zero-retention for comic content by default**:
- Captures, imported pages, archive page bytes, OCR text, translations, corrections, and intermediate page artifacts remain scoped to the active operation/session.
- Do not add comic content to DataStore, databases, files, app cache, logs, analytics, backups, gallery, history, or cloud storage.
- Do not persist URI permissions for the session-only folder/archive workflow.
- Release bitmaps, encoded page bytes, ImageReader buffers, recognizers, translators, and provider resources on completion, cancellation, failure, projection stop, service destruction, and startup recovery where applicable.
- Do not add persistent translation history, resumable batch queues, saved glossaries, bookmarks, or per-page metadata.

The zero-retention CI guard is a source-level regression check. It does not prove SDK-internal behavior, every Android process-death path, or remote provider retention.

## Lifecycle and resource ownership

- `OverlayService` owns `ScreenCaptureManager` and the active MediaProjection.
- `ScreenCaptureManager` owns its VirtualDisplay and ImageReader; capture closes acquired Images and recycles temporary bitmaps in `finally` paths. Display geometry and captured-content resize changes replace the reader/surface and reconfigure the virtual display; a failed reconfiguration attempts to preserve the prior capture surface.
- Projection stop and service destruction are safe when they race. Cleanup clears references before platform release calls and attempts resources independently so one exception does not skip the remaining cleanup.
- OCR and translation managers own ML Kit clients. Lazy in-flight resource leases defer native close until active operations release their leases.
- Coroutine cancellation propagates; it is not converted into an ordinary empty OCR/capture result.
- OCR recognizer and translation work are bounded by concurrency gates. Fast mode may retire unused Japanese/Korean recognizer clients after distinctive script detection and falls back when the next page's script differs. Unknown, Chinese, and Devanagari cases retain broad recognizer coverage.
- Fast OCR may downscale the temporary working bitmap for eligible pages; returned bounds are restored to the source image. Oversized long pages use sequential tiles. Full mode retains full source resolution.
- The studio owns its imported bitmap and native resources for the dialog lifetime. Its bitmap retainer handles in-flight work and defers recycling until leases are released.

## Build and verification

- Fast CI validates retry-helper behavior, JVM unit tests, and the static zero-retention guard.
- Android 16/API 36 emulator CI executes multilingual OCR, studio import/SAF, accessibility semantics, adaptive layout, and predictive-back instrumentation.
- The milestone workflow builds and verifies a phone-specific ARM64 APK on manual dispatch, a `v*` tag, or a milestone commit containing `[build-apk]`. A skipped APK job means that run produced no APK.
- Run #1154 passed fast validation and all 45 Android 16 instrumentation tests. Its report artifact records synthetic fixture timings only; it did not build an APK because the APK gate was not requested.
- The current benchmark is an emulator/synthetic-fixture baseline, not a real-comic accuracy result or physical-device performance measurement.

## Current limitations and verification gaps

- There is no dedicated persistent reader/library, saved reading progress, bookmark, export, or history. Session-only image, ZIP/CBZ, and SAF folder workflows are implemented in the studio.
- Texture-aware inpainting is not implemented. Gradient reconstruction is intentionally conservative and leaves textured or irregular artwork to a transparent fallback.
- Physical-device OCR accuracy on real manga/webtoon content, low-end memory/latency/battery profiles, picker/provider interoperability, and large-archive cancellation behavior remain to be verified.
- MediaProjection system Stop, lock/unlock, process death/restart, Android 13–16 OEM behavior, foldables, cutouts, and physical TalkBack behavior still require device testing.
- The current Android 16 emulator tests do not establish a production-signed release. Stable signing secrets and first production release are not configured/verified.

Update this document whenever platform versions, permissions, app flows, provider behavior, persistent keys, resource ownership, or verification evidence changes.
