# IRISORA Roadmap

Status labels: **Verified**, **In progress**, **Planned**, **Blocked**. A feature is not Verified without evidence recorded in IMPLEMENTATION_STATUS.md.

## Phase 0 — Foundation and identity
- [x] Confirm product identity: IRISORA — Stories Beyond Language.
- [x] Define GODHOOD engineering constitution and ARISE execution protocol.
- [ ] Apply monochrome brand system consistently across launcher, app shell, dialogs, and notifications (launcher, in-app header, and notification status-bar icon use the monochrome mark; dialogs and remaining surfaces still need review).
- [x] Explain zero-retention, no-history, and per-session online text consent on the home screen.
- [x] Establish automated unit-test baseline and regression checks (54 source test cases: six OCR sanitizer, four online-consent policy, five reading-order policy, nine recognizer-selection policy, five OCR script-detection policy, six translation-script policy, three cancellation-policy cases, three resource-close policy cases, seven capture-geometry policy cases, four duplicate-overlay-start policy cases, and two OCR concurrency-gate cases; normal pushes run unit validation, while APK production is milestone-triggered).
- [x] Document architecture, data flows, permissions, and provider privacy (`ARCHITECTURE.md`; implementation facts reviewed against the manifest, activity, managers, and settings store).

## Phase 1 — Stabilize existing translator
- [ ] Audit MediaProjection and foreground-service lifecycle across Android versions (partial hardening merged: capture initialization failure stops the service; capture/projection cleanup is idempotent; duplicate starts are rejected; scan jobs are cancelled before SDK cleanup; selector state prevents overlapping scans; default-display and Android 14 captured-content size changes resize the capture pipeline; Android-version matrix and device runtime remain unverified).
- [ ] Audit OCR recognizer selection, concurrency, deduplication, reading order, and memory pressure. Reading-order, Fast-mode selection, script detection, and a two-request concurrency gate have pure Kotlin tests; ML Kit runtime behavior and measured performance remain unverified.
- [ ] Expand OCR and translation regression tests with representative multilingual image fixtures (current 54 tests cover sanitizer, consent, reading order, recognizer selection, OCR/translation script detection, cancellation, resource-close, capture geometry, duplicate overlay starts, and OCR concurrency; no image-based OCR fixtures yet).
- [ ] Improve cancellation, retry, timeout, and provider error handling (partial fixes merged in PRs #4 and #6: offline model inventory propagates coroutine cancellation; overlay shutdown cancels scan jobs before closing ML Kit clients; three tests each cover cancellation and independent resource cleanup).
- [ ] Validate offline model download/install/remove and supported language pairs (Latin-script Spanish/French text now defers to ML Kit language identification instead of being assumed English; six policy tests passed in run #297).
- [x] Add a screen-reader text summary and polite live updates for translated overlay content (run #237 passed; individual virtual nodes and device-level TalkBack behavior remain).
- [ ] Verify overlay geometry, clipping, rotation, density, and full accessibility behavior (partial implementation merged in PRs #7 and #14: default-display rotation/density and Android 14 captured-app-window resize events update the virtual display and ImageReader safely; geometry tests pass; physical rotation, app-window capture, foldable runtime behavior, and clipping remain unverified).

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
- [ ] Keep OCR corrections and glossary edits in active session memory only; discard them when the session ends.
- [ ] Better text layout for vertical writing, CJK line breaking, and mixed scripts.
- [ ] Advanced background restoration/inpainting with a safe fallback.

## Phase 4 — Reader and batch workflows
- [ ] Built-in comic reader for local folders and supported archives.
- [ ] Batch translation only as an ephemeral active session; cancellation or exit must purge all intermediate page data (no resumable persistent queue).
- [x] No translation export, save-to-gallery, library copy, or history feature in the default product; translated output exists only on-screen during the active session.
- [ ] Session-only series context; no persisted page text, glossary content, bookmarks, reading history, or per-series content metadata.

## Phase 5 — Performance, privacy, and release readiness
- [x] Add and validate a CI source guard against page-content persistence APIs (run #279 passed across 19 production Kotlin files and 20 reviewed settings keys; full device/runtime audit remains outstanding).
- [ ] Profile OCR/translation latency, memory, battery, and large-page behavior.
- [ ] Complete zero-retention audit across files, databases, cache, logs, backups, gallery, and process-death recovery (static source inspection has found no page-content persistence path; device/runtime and provider verification remain).
- [x] Per-session disclosure and explicit opt-in before cloud text transmission; no default uploads. Provider-side retention is disclosed and remains subject to provider terms.
- [ ] Tablet, foldable, landscape, and accessibility validation.
- [ ] Release signing and reproducible release workflow.
- [ ] Physical-device smoke tests and crash-free verification.

## Execution order

Always fix regressions and security/lifecycle issues before adding major features. Work in small increments; update this roadmap as evidence changes.
