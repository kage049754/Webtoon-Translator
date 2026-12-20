# IRISORA Implementation Status

Last updated: 2026-12-20

## Repository baseline

- Repository: https://github.com/kage049754/Webtoon-Translator
- Active baseline branch: development/webtoon-studio-roadmap
- Baseline commit: e8092075e46e6c0caae4cb327a9d99efa59b58cd
- Android stack: Kotlin, Jetpack Compose, AndroidX DataStore, ML Kit OCR and on-device translation.
- Existing features observed: floating MediaProjection overlay, scan-area selection, offline translation, MyMemory/Gemini online provider paths, secure Gemini key storage, overlay typography and background settings.

## Verified CI baseline

- Workflow: Build Debug APK
- Run: #161
- Run ID: 50641331986
- Commit: e8092075e46e6c0caae4cb327a9d99efa59b58cd
- Result: success
- Build, APK verification, and artifact upload steps all completed successfully.
- Artifact: webtoon-translator-debug-apk
- Artifact ID: 17372581142
- Size: 61,868,334 bytes
- SHA-256: 3261b60105f4ad1e8ef3074ae93f3dfdfe184b07bd91090482272d17cc6c5270
- Runtime testing on a physical Android device: not yet verified in this session.

## Product decisions

- Translation retention: **zero-retention by default**. One-click translations exist only for the active session; source captures, OCR text, translated text/images, and intermediate artifacts must be purged on completion, cancellation, failure, exit, and startup recovery. No automatic history, library entry, gallery save, backup, or cloud upload.
- Cloud: not required for the default flow. Any online translation must be an explicit per-session opt-in with a clear upload disclosure.
- Model storage exception: installed OCR/translation model packs are app resources, not user comic content; their storage footprint must be disclosed and they must be removable. A truly zero-residual-storage mode cannot simultaneously guarantee offline translation unless the required models are already supplied by the platform or fetched online transiently.

- Name: IRISORA
- Tagline: Stories Beyond Language.
- Logo: simple modern black-and-white.
- Supported content category: webtoons, manhwa, manga, manhua, and other illustrated comics.
- Experience: floating overlay plus image translation studio.
- Privacy: hybrid/offline-first, online providers optional.
- Planned capabilities: advanced background restoration, glossary, batch translation, manual OCR correction, translation history, export, and built-in comic reader.

## Current work

- GODHOOD and ARISE governance documents: established on the branding foundation branch.
- Zero-retention behavior: requirement recorded in GODHOOD and roadmap; implementation audit not yet performed.
- IRISORA branding integration: in progress.
- Detailed source audit and zero-retention implementation audit: pending.
