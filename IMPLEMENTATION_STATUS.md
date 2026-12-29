# Implementation Status

Updated: 2026-12-29

## Current repository state

- Repository: `kage049754/Webtoon-Translator`
- Active branch: `fix/irisora-branding-apk`
- Base branch: `main`
- Pull request: [#89 — Fix IRISORA branding and Android APK compatibility](https://github.com/kage049754/Webtoon-Translator/pull/89) (draft; not merged)
- Latest source commit: `db8ed6c784ef435637be2c027a8739f60ad3d6be`

## Latest CI evidence

- Workflow: [run #1226](https://github.com/kage049754/Webtoon-Translator/actions/runs/52539129525)
- Run ID: `52539129525`
- Job ID: `162552036168`
- Commit: `db8ed6c784ef435637be2c027a8739f60ad3d6be`
- Result: success
- Passed: unit tests, Android lint, ARM64/ARMv7 debug APK assembly, APK existence/checksum verification and artifact upload.
- Artifact ID: `18151418236`
- Artifact name: `irisora-arm-debug-apks`
- Artifact expires: 2027-03-29

## Verified APKs

| Variant | Size | SHA-256 |
|---|---:|---|
| ARM64 | 46,571,832 bytes | `a0449a380396f07800f34a70c6534d63e28802821b08c023dfc2f7407f36e238` |
| ARMv7 | 37,117,394 bytes | `9bff75e62e93dc6e6e5b38868e6a9706d72467d65510cae4858282c6197a7050` |

Both APKs were downloaded from the uploaded artifact, extracted and checked locally. Each contains only its intended ARM native libraries and includes IRISORA branding. These are debug APKs, not a signed production release. The source changes were built in run #1225; run #1226 rebuilt the documentation-updated HEAD with the same checks passing.

## Verified implementation

- IRISORA app label, launcher artwork, home-screen identity and overlay feedback.
- ARM ABI split packaging.
- Android 16/API 36 compile and target SDK.
- AGP 8.13.2, Kotlin 2.3.20, Compose BOM 2026.04.01, Gradle 8.14.9 and JDK 17.
- Edge-to-edge safe drawing insets, keyboard resize behavior and MediaProjection captured-content resize handling.
- Language policy prioritizes kana/Hangul evidence and rejects false English for Han-only ambiguous text.
- Automatic fast OCR rotates CJK recognizer coverage instead of remaining Latin-only.
- Dialogue line grouping uses stricter geometry to reduce cross-bubble joins.
- Japanese and Chinese line joining avoids artificial spaces.
- Unit tests cover language selection, recognizer scheduling, line grouping and multilingual line joining.

## Resolved CI failures

- Initial Android 16 attempts could not locate `sdkmanager`; workflow now locates it beneath ANDROID_HOME.
- SDK license acceptance initially failed because the `yes` process receives SIGPIPE; workflow disables pipefail only around that license pipeline.
- Kotlin 2.2 metadata crashed the old Compose lint detector; upgraded AGP/Kotlin/Compose tooling.
- Kotlin 2.3 rejected the legacy `kotlinOptions.jvmTarget`; migrated to the compilerOptions DSL.
- Final run #1222 passed all required checks.

## Remaining validation / next action

1. Improve speech-bubble boundary detection, original-text removal, background reconstruction and translated-text fitting.
2. Validate screen capture, orientation changes, MediaProjection resize callbacks, edge-to-edge and overlay alignment on physical Android 13–16 devices.
3. Profile speed, memory and battery on low-end phones and tablets.
4. Add representative multilingual OCR regression samples.

Physical-device installation and real-world OCR accuracy have not been verified in this environment. The LMArena challenger was not contacted because no LMArena connector is available in this session; ChatGPT performed implementation and CI verification.


## ARISE checkpoint — vertical writing OCR grouping (2026-12-30)

- Repository: `kage049754/Webtoon-Translator`; branch: `fix/irisora-branding-apk`; PR #89 remains a draft and is not merged.
- Base commit before this batch: `e557303bc33fa1e50f4c3d6f92188066c62e3d9a`.
- Batch: classify tall OCR boxes as vertical columns, group adjacent vertical columns right-to-left with overlap/spacing guards, preserve horizontal left-to-right grouping, and retain writing orientation on merged OCR regions.
- Regression coverage: synthetic geometry tests for orientation classification, right-to-left adjacency, wrong-direction rejection, distant-bubble separation, insufficient vertical overlap, mixed orientations, and unchanged horizontal ordering.
- CI state: awaiting the push workflow for this batch; do not mark verified until unit tests, Android lint and the workflow result complete.
- Physical-device validation of vertical manga/manhwa OCR and overlay placement remains outstanding.
