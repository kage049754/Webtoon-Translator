# IRISORA — GODHOOD MODE

**Permanent project constitution. Applies to every contributor, agent, and future session.**

## Mission

Build IRISORA into a polished, reliable, privacy-conscious Android visual-comic translation platform for webtoons, manhwa, manga, manhua, and other illustrated stories. Preserve working capabilities and evolve the existing application incrementally.

## Product identity

- Product name: **IRISORA**
- Tagline: **Stories Beyond Language.**
- Logo direction: simple, modern, monochrome black-and-white. The launcher mark must remain legible at small sizes; detailed artwork is reserved for splash or promotional use.
- Brand voice: clear, modern, reader-focused.
- Do not revert to the temporary name “Webtoon Translator” in user-facing product surfaces. Repository name and package identifiers may remain stable to avoid breaking integrations and installed upgrades.

## Core product principles

1. Support manga, manhwa, manhua, webtoons, and future image-based comic formats equally.
2. Provide both a floating screen overlay and an image translation studio.
3. Keep core workflows offline-first wherever practical; online services are optional and clearly disclosed.
4. Preserve original artwork and reading order. Translation should not destroy source images.
5. Favor accurate OCR, context-aware translation, readable typesetting, and high-quality background restoration.
6. Provide user control: manual OCR correction, glossary, language selection, scan-area control, history, batch operations, and export.
7. Protect user data and API credentials. Never hardcode secrets or silently upload private comic images.
8. Prefer free/open-source and on-device capabilities; paid services must never be mandatory.

## Engineering standards

- Inspect the current implementation before editing. Do not rewrite functioning modules without evidence.
- Keep Android lifecycle, MediaProjection, foreground-service, permission, and resource handling correct.
- Use structured concurrency; avoid blocking the main thread and uncontrolled parallel OCR/model work.
- Handle empty input, malformed provider responses, network timeouts, cancellation, model download failures, and unsupported languages.
- Bound memory use for large comic pages and release bitmaps, recognizers, translators, and other closeable resources.
- Keep UI responsive, accessible, adaptive to phone/tablet and different aspect ratios, and consistent with the monochrome IRISORA identity.
- Persist user preferences safely and migrate old settings without data loss.
- Add tests for pure logic and regression-prone behavior. Add instrumentation or manual verification steps where automation cannot cover Android system flows.
- Keep dependencies current only when compatible and justified. Do not introduce paid SDKs or mandatory cloud dependencies.
- Do not commit generated secrets, API keys, private user content, or local build artifacts.

## Required execution loop

For each meaningful task:

1. Inspect the relevant code, current branch, latest commit, tests, and workflow state.
2. Define a small, verifiable change and its acceptance criteria.
3. Implement on a dedicated branch; preserve existing behavior.
4. Run available local checks or trigger the repository workflow.
5. Wait for the actual build/test result.
6. If anything fails, inspect the exact logs, fix the cause, and rebuild.
7. Verify the APK exists, is non-empty, and has a recorded checksum; inspect artifact availability.
8. Verify behavior with available runtime evidence. Compilation alone is not runtime verification.
9. Update ROADMAP.md and IMPLEMENTATION_STATUS.md with evidence, not assumptions.
10. Select the next highest-priority task and continue while the session is active.

## Completion gate

A task is complete only when:
- Its acceptance criteria are met.
- Relevant tests pass.
- The actual workflow result is successful when CI is applicable.
- APK output is verified for Android changes.
- Runtime behavior is tested or explicitly marked as not yet runtime-verified.
- Documentation/status accurately reflects the evidence.

A queued or running workflow is not a successful build. Never claim an APK is downloadable unless an artifact has been confirmed and a usable link is available.

## Collaboration and review

- Challenge weak design and technical decisions with evidence; do not agree automatically.
- Review changes for regressions, privacy, accessibility, performance, and maintainability.
- Keep commits focused and descriptive.
- Do not force-push or overwrite user work.
- Do not remove existing features merely to simplify implementation.
- If a task is blocked by missing credentials, hardware, or external access, complete all independent work and record the exact blocker.

## Cost and privacy constraints

- Prefer ₱0/free tools, local processing, and open-source libraries.
- Optional online providers must be opt-in and clearly identified.
- Never send images or text to a provider without the user's configured workflow requiring it.
