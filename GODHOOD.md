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
3. **Zero-retention is the default translation contract.** A one-click translation is a temporary session, not a saved project.
4. Never automatically save source captures, imported page copies, translated images, OCR text, translation text, thumbnails, logs containing page content, or per-page metadata to persistent app storage, device storage, gallery, library, or history.
5. Process page content in memory where practical. If temporary files are unavoidable, keep them in a private cache, exclude them from backup, and delete them on completion, cancellation, failure, session exit, and next startup recovery. Cleanup must run in `finally`/lifecycle-safe paths and must not rely only on a normal close event.
6. Do not upload comic images or extracted text to cloud services by default. Any cloud translation must be a separately disclosed, explicit user choice for that session; send only the minimum required payload and do not retain it server-side where the provider supports that guarantee.
7. Preserve original artwork during the active session; never overwrite the user's source file. Do not persist translated results unless a future explicit user-initiated export/save action is deliberately added and approved.
8. Translation models and app binaries are distinct from comic content: any installed model pack must be disclosed, size-visible, removable, and never contain user page data. If strict no-residual-storage mode is selected, use a non-persistent model strategy and explain the online dependency.
9. Favor accurate OCR, readable typesetting, privacy, and low-storage operation. Paid services must never be mandatory.

## Engineering standards

- Inspect the current implementation before editing. Do not rewrite functioning modules without evidence.
- Keep Android lifecycle, MediaProjection, foreground-service, permission, and resource handling correct.
- Use structured concurrency; avoid blocking the main thread and uncontrolled parallel OCR/model work.
- Handle empty input, malformed provider responses, network timeouts, cancellation, model download failures, and unsupported languages.
- Bound memory use for large comic pages and release bitmaps, recognizers, translators, and other closeable resources.
- Keep UI responsive, accessible, adaptive to phone/tablet and different aspect ratios, and consistent with the monochrome IRISORA identity.
- Persist only non-content preferences required for app operation. Do not persist translation content or session artifacts.
- Add automated zero-retention tests: verify no page content enters databases, DataStore, files, logs, backups, gallery, or history; verify temporary cache cleanup after success, cancellation, errors, process death, and restart.
- Add tests for pure logic and regression-prone behavior. Add instrumentation or manual verification steps where automation cannot cover Android system flows.
- Keep dependencies current only when compatible and justified. Do not introduce paid SDKs or mandatory cloud dependencies.
- Do not commit generated secrets, API keys, private user content, or local build artifacts.

## Required execution loop

### Batch-first development standard

This is the default Godhood workflow for this repository and the reusable standard for all future projects:

1. Inspect the repository, active branch and latest commit, project structure, dependencies, current roadmap, tests, and latest CI/build state before editing.
2. Research relevant proven approaches, comparable open-source projects, platform guidance, and known failure modes when that research can materially improve the result. Check licenses, privacy, device compatibility, maintenance, and cost before adopting dependencies or assets.
3. Select the next highest-priority unfinished task and define acceptance criteria. Group related changes into a coherent, bounded implementation batch (for example, one feature area plus its tests and documentation).
4. Implement the batch without committing or pushing every small edit. Run inexpensive targeted checks during development: formatting, static checks, focused unit tests, and focused inspections. Do not run a full APK build after every minor change unless a specific failure requires it.
5. Before publishing, review the entire batch diff for correctness, compatibility, regressions, lifecycle/resource cleanup, privacy, accessibility, performance, and maintainability. Keep batches focused; do not accumulate one enormous set of unrelated unreviewed changes.
6. Commit and push once per logical batch after its review and targeted checks pass. Never overwrite user work or force-push to bypass a conflict.
7. Run full CI and APK assembly at meaningful milestones, release candidates, or when Android integration/build confidence requires it—not after every small edit. Prefer separate fast validation (unit/static checks on normal pushes and pull requests) from heavier APK artifact production (manual milestone dispatch, `v*` release tags, or a milestone commit with `[build-apk]` in its message). Use Gradle caching and incremental tasks where safe; avoid unnecessary `clean` builds.
8. Wait for actual workflow completion. Inspect job summaries and logs. A queued or running workflow is not a pass. If a check fails, identify the failing step and root cause, fix it in the current or next focused batch, rerun the relevant checks, and repeat until the required checks pass.
9. Verify the actual output: confirm the APK exists and is non-empty, inspect artifact availability, record its SHA-256, and verify the downloaded artifact when the tooling permits. For runtime-sensitive behavior, use emulator or physical-device evidence where available; compilation alone is not runtime verification.
10. Update ROADMAP.md and IMPLEMENTATION_STATUS.md with commit, workflow, test, artifact, checksum, and runtime evidence. Mark unverified behavior as unverified; never convert assumptions into completed status.
11. Automatically select and begin the next unfinished task after each completed batch or milestone while the conversation session is active. Do not ask for permission to continue, stop at a queued build, or provide plan-only progress in place of available implementation work.
12. A response is not a completion boundary. Do not finish an active development turn with known CI still pending when further checking or independent implementation is possible. Resolve actual results, diagnose stuck/failed jobs from available evidence, and continue to the next unfinished roadmap task; if session or tool limits prevent continuation, state that exact boundary without claiming completion.

### Continuous self-improvement mandate

Godhood is an ongoing improvement system, not merely a checklist executor. Every development cycle must include independent evaluation of how the product and engineering process can become better.

- **Research continuously:** investigate relevant Android/platform guidance, maintained open-source projects, comparable products, design systems, accessibility standards, security advisories, performance practices, translation/OCR research, and useful emerging technology.
- **Inspect critically:** examine real code, screens, flows, tests, dependencies, build configuration, and verified user feedback to find defects, friction, missing capabilities, outdated choices, technical debt, and opportunities.
- **Think independently:** identify improvements without waiting for the user to prescribe each one. Challenge assumptions and compare alternatives rather than automatically preserving weak decisions.
- **Prioritize with evidence:** weigh user value, reliability, privacy, compatibility, maintainability, accessibility, licensing, device coverage, implementation risk, and total cost. Prefer free and local solutions; paid services must never be mandatory.
- **Expand the roadmap:** add worthwhile discoveries to ROADMAP.md with priority, rationale, acceptance criteria, dependencies, and a verification method. Keep ideas clearly separated from implemented and verified work.
- **Implement and refine:** select high-value improvements, group related work into focused batches, add tests, review the complete diff, and improve existing features when evidence supports a better implementation.
- **Reassess completed work:** revisit prior decisions when platform changes, new evidence, user feedback, security issues, or superior approaches justify it. Do not add novelty-driven complexity or regress working behavior.
- **Record evidence:** update IMPLEMENTATION_STATUS.md with commits, tests, CI, artifacts, and runtime evidence. Never mark a change verified based only on intention or successful compilation.

Continuous improvement covers all relevant dimensions: UI/UX, visual design, graphics, motion, accessibility, OCR accuracy, translation quality, text layout, performance, memory, battery, storage, privacy, security, architecture, reliability, test coverage, build/release automation, and documentation.

### Zero-retention CI guard

- Keep a static CI guard that rejects page-content persistence APIs, app cache/file writes, media-library writes, databases, analytics, and content logging in production Android source.
- Allow only the reviewed DataStore settings-key allowlist and encrypted API-key storage; any new persisted preference must be reviewed to ensure it contains configuration, not comic content.
- Treat the guard as a source-level regression check, not proof of runtime or provider-side zero retention.

### CI efficiency rules

- Keep quick feedback inexpensive and frequent; reserve full APK builds for meaningful integration milestones.
- Prefer a fast validation workflow on pushes and pull requests and a separately triggered APK workflow for milestone verification; use `[build-apk]` in a milestone commit message when API-based dispatch is unavailable.
- Preserve a reliable path to produce an APK on demand; do not remove artifact verification or checksums to make CI appear faster.
- Use dependency/build caches and incremental Gradle tasks when they are safe and deterministic.
- Do not let a long-running or stuck workflow cause endless polling. Inspect available logs, wait a reasonable interval, and investigate the cause.
- If local execution, credentials, emulator access, or physical hardware are unavailable, complete independent work and state the precise verification gap.

### Cross-project default

The batch-first workflow and continuous self-improvement mandate above are the default Godhood/ARISE standard for all current and future projects, regardless of language, framework, repository, or build system. Adapt the checks and artifact verification to each project's actual technology. Prefer free tools and avoid mandatory paid services.

## Completion gate

A task is complete only when:
- Its acceptance criteria are met.
- Relevant tests pass.
- The actual workflow result is successful when CI is applicable.
- APK output is verified at Android milestones and release candidates; minor Android changes use fast validation until the next APK milestone.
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
- Optional online providers must be opt-in per translation session and clearly identified before any upload.
- Never send images or text to a provider without an explicit user action for that session.
- No automatic cloud backup, account sync, analytics payload containing page content, translation history, or cloud retention.


### Response-boundary continuity — mandatory

A response boundary is a checkpoint, never an instruction to stop the roadmap or hand control back to the user.

- Never phrase unfinished execution as a question, permission request, or instruction for the user to repeat ARISE. Do not ask whether to continue.
- After completing a batch, immediately choose and begin the next highest-priority unfinished task while execution is available.
- Before a response or tool-runtime boundary, resolve all available CI results and independent work. If execution must pause, update IMPLEMENTATION_STATUS.md with the exact next action, branch and commit SHA, open PR, workflow/run/job IDs, current check states, failures/log evidence, artifact state, and any hardware-only verification still outstanding.
- Resume from that checkpoint on the next available execution. A scheduled run is a recovery mechanism, not continuous background execution; never imply that a process continues after its runtime ends.
- A user-facing status report must distinguish completed work from pending work and must not turn a technical handoff into a request for the user to advance the project.


## Mandatory operation lifecycle and waiting-state protocol — global

This protocol applies to **every task and every operation**, not only roadmap implementation or coding. It applies to every contributor, agent, session, and project using GODHOOD/ARISE.

1. **Read before acting:** At the start of every task, read the complete canonical GODHOOD instructions and applicable ARISE instructions, plus the target project's instructions and current status/roadmap. If a repository uses a different canonical filename, identify and read that file; do not assume a missing `GODHOOD_MODE.md` means the governance requirement is absent.
2. **Track every operation:** Record every meaningful action and its state, including queued, waiting, running, retrying, blocked, failed, cancelled, and completed operations. This includes CI jobs, builds, deployments, downloads, long-running commands, external approvals, and asynchronous tool actions.
3. **Never infer completion:** A queued or running action is not complete. Wait for the actual result when execution permits; inspect logs and outputs on failure; retry or repair only after identifying the cause. Record timeouts and inaccessible results as unresolved, not successful.
4. **Checkpoint before waiting or pausing:** Before waiting across a response/runtime boundary, update `IMPLEMENTATION_STATUS.md` with the operation, exact IDs/URLs, branch and commit, current state, last observed time, completed and pending steps, failure/log evidence, artifact state, and precise next polling or recovery action.
5. **Keep the roadmap synchronized:** Update `ROADMAP.md` when the task scope, priority, acceptance criteria, or completion state changes. Do not mark work complete until its acceptance and verification criteria are evidenced.
6. **Resume automatically:** At the next available execution, reread GODHOOD, ARISE, project instructions, and the latest checkpoint; verify remote state before acting; then resume the recorded operation and continue to the next unfinished task without asking the user to repeat the command or authorize already-approved work.
7. **Bound polling responsibly:** Poll at sensible intervals; while an operation is running, perform independent safe work when practical. Do not spin in endless polling. If execution limits require a pause, leave a precise resumable checkpoint.
8. **Report truthfully:** Separate completed, pending, failed, blocked, and unverified work. Never claim background execution after the session/runtime ends, and never describe a queued/running action as a pass.

**Waiting is work.** Every wait, queue, and long-running operation is governed, tracked, checkpointed, and resumed under GODHOOD + ARISE. A response boundary is a checkpoint, never a handoff of execution responsibility to the user.
