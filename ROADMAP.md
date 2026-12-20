# IRISORA Roadmap

Status labels: **Verified**, **In progress**, **Planned**, **Blocked**. A feature is not Verified without evidence recorded in IMPLEMENTATION_STATUS.md.

## Phase 0 — Foundation and identity
- [x] Confirm product identity: IRISORA — Stories Beyond Language.
- [x] Define GODHOOD engineering constitution and ARISE execution protocol.
- [ ] Apply monochrome brand system consistently across launcher, app shell, dialogs, and notifications.
- [ ] Establish automated unit-test baseline and regression checks.
- [ ] Document architecture, data flows, permissions, and provider privacy.

## Phase 1 — Stabilize existing translator
- [ ] Audit MediaProjection and foreground-service lifecycle across Android versions.
- [ ] Audit OCR recognizer selection, concurrency, deduplication, reading order, and memory pressure.
- [ ] Add OCR and translation regression tests with representative multilingual fixtures.
- [ ] Improve cancellation, retry, timeout, and provider error handling.
- [ ] Validate offline model download/install/remove and supported language pairs.
- [ ] Verify overlay geometry, clipping, rotation, density, and accessibility.

## Phase 2 — Image Translation Studio
- [ ] Import images using Android Photo Picker / Storage Access Framework.
- [ ] Preview, zoom, pan, and crop comic pages.
- [ ] OCR blocks with editable text and bounding boxes.
- [ ] Manual OCR correction and re-run translation.
- [ ] Display translated result as a session-only overlay/preview; do not write it to gallery or persistent storage.
- [ ] If explicit export is ever offered, require a deliberate save action and keep it outside the default one-click flow.

## Phase 3 — Translation quality
- [ ] Context-aware translation using neighboring bubbles and reading order.
- [ ] Glossary and user terminology overrides.
- [ ] Remove/disable automatic translation history and per-page correction persistence; keep corrections in-session only.
- [ ] Better text layout for vertical writing, CJK line breaking, and mixed scripts.
- [ ] Advanced background restoration/inpainting with a safe fallback.

## Phase 4 — Reader and batch workflows
- [ ] Built-in comic reader for local folders and supported archives.
- [ ] Batch translation only as an ephemeral active session; cancellation or exit must purge all intermediate page data (no resumable persistent queue).
- [ ] Do not provide automatic export; any future export must be explicit, opt-in, and user-triggered.
- [ ] Series-level language and glossary preferences.

## Phase 5 — Performance, privacy, and release readiness
- [ ] Profile OCR/translation latency, memory, battery, and large-page behavior.
- [ ] Zero-retention audit across files, databases, cache, logs, backups, gallery, and process-death recovery.
- [ ] Per-session disclosure and explicit opt-in for any cloud translation; no default uploads or server-side retention.
- [ ] Tablet, foldable, landscape, and accessibility validation.
- [ ] Release signing and reproducible release workflow.
- [ ] Physical-device smoke tests and crash-free verification.

## Execution order

Always fix regressions and security/lifecycle issues before adding major features. Work in small increments; update this roadmap as evidence changes.
