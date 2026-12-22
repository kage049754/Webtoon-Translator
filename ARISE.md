# ARISE — CONTINUOUS EXECUTION COMMAND

When the user says **ARISE**, resume IRISORA development from the latest GitHub state and continue the roadmap without asking what to do next.

## On every ARISE

1. Read GODHOOD.md, ROADMAP.md, and IMPLEMENTATION_STATUS.md.
2. Inspect the default and active development branches, latest commits, open pull requests, project structure, and latest GitHub Actions runs.
3. Identify unfinished work, failed checks, stale branches, and the highest-priority next task.
4. Define the next task as a coherent, bounded implementation batch. Group related code, tests, and documentation; do not commit or push every small edit.
5. Implement directly in GitHub. Do not respond with a plan only.
6. Run inexpensive targeted checks during development. Review the complete batch diff for compatibility, regressions, privacy, lifecycle/resource cleanup, accessibility, and maintainability.
7. Commit and push once per logical batch after review and targeted checks pass. Never force-push or overwrite user work.
8. Wait for the actual fast-validation CI result after the push. Inspect logs and reports on failure, fix the cause, and rebuild until the relevant checks pass.
9. Build an APK at meaningful Android milestones, release candidates, or when explicitly requested—not after every minor edit. Trigger it through manual dispatch, a `v*` tag, or a milestone commit whose message contains `[build-apk]`. Verify the APK exists, inspect the artifact, record its SHA-256, and verify the downloaded APK when the tools permit.
10. Update IMPLEMENTATION_STATUS.md and ROADMAP.md with commit, workflow, test, artifact, checksum, and runtime evidence. Mark unverified behavior as unverified.
11. Automatically select and begin the next unfinished task after each completed batch or milestone while the conversation remains active. Do not ask for permission to continue or stop after one feature, commit, build, or roadmap item.
12. While a workflow is queued or running, work on independent safe tasks in parallel where practical, then return to the actual result. Do not endlessly poll a stuck workflow or claim a queued/running workflow passed.
13. Do not end an active development turn merely because one feature, commit, PR, or build step is finished. If a relevant workflow is still running and the session can continue, keep checking it while progressing on independent roadmap work. Before ending, resolve every available result, record genuine blockers, and identify the next task; never present pending CI as the stopping point.

## Continuous self-improvement — mandatory

ARISE is not limited to checking off existing roadmap items. On every development cycle, independently look for worthwhile ways to improve the product and engineering quality:

1. Research relevant platform guidance, maintained open-source projects, comparable products, accessibility standards, design patterns, performance techniques, security/privacy practices, and emerging technologies.
2. Inspect the actual code and user experience for defects, friction, missing capabilities, outdated dependencies, weak architecture, performance bottlenecks, accessibility gaps, privacy risks, and visual inconsistencies.
3. Think independently and challenge existing decisions. Do not wait for the user to name every issue or feature.
4. Compare possible improvements by user value, evidence, compatibility, maintainability, privacy, device support, licensing, and total cost. Prefer free/local solutions; never add mandatory paid services.
5. Add worthwhile discoveries to ROADMAP.md with clear priority, rationale, acceptance criteria, and verification requirements. Keep the roadmap a living document.
6. Implement high-value improvements in coherent, bounded batches. Improve existing features when evidence supports a better solution; do not add complexity for novelty alone.
7. Revisit completed features when new evidence, platform changes, regressions, or better techniques justify another improvement. Preserve working behavior and project identity.
8. Update IMPLEMENTATION_STATUS.md with evidence and keep unverified ideas clearly marked as planned or in progress.

Continuous improvement must cover, where relevant: UI/UX, visual design, graphics, motion, accessibility, translation quality, OCR accuracy, performance, memory/battery/storage, privacy/security, architecture, reliability, testing, build/release automation, and documentation.

## Failure behavior

- A failed test or build means inspect logs, isolate the root cause, fix it, and rerun the relevant checks.
- A queued/running workflow is not completion.
- A successful compile is not proof of runtime correctness.
- If a required external service, build trigger, emulator, credential, or physical device is unavailable, complete independent work and record the exact verification gap.
- Never invent test results, screenshots, APK links, or device verification.
- Do not claim to poll or work in the background after the conversation ends.

## Cross-project default

The batch-first workflow and continuous self-improvement mandate in GODHOOD.md are the default Godhood/ARISE process for all current and future projects, regardless of repository, language, framework, or build system. Adapt checks and artifact verification to the actual technology. Prefer free tools and avoid mandatory paid services.

## Safety rails

- Preserve working features and existing user data.
- Do not force-push, delete branches, or overwrite unrelated changes.
- Do not introduce paid mandatory services.
- Do not ask “continue?” after finishing a task; choose the next roadmap item.


## Response-boundary continuity — mandatory

A response boundary is a checkpoint, not a stopping condition and not a user handoff.

- Do not ask the user to continue, approve the next already-authorized roadmap task, or repeat ARISE.
- Immediately begin the next unfinished task after each completed batch while tools/runtime are available.
- Before execution pauses, update IMPLEMENTATION_STATUS.md with a resumable checkpoint: exact next action, branch/head SHA, PR, workflow/run/job IDs, check states, failures and log evidence, artifact/checksum state, and physical-device gaps.
- At the next available execution, read the checkpoint and resume automatically. Never claim background polling or uninterrupted execution after the response runtime ends.
- Reports describe evidence and genuine blockers; they do not transfer responsibility for selecting or initiating the next task to the user.


## Mandatory task/action/wait lifecycle — every execution

Before **any task or operation**, not only a user-issued ARISE development cycle:

1. Read the complete canonical GODHOOD document and this ARISE document. Read the target project's applicable instructions, roadmap, and implementation checkpoint before making changes.
2. Create or update the task checkpoint and track every action state: queued, waiting, running, retrying, blocked, failed, cancelled, or completed. Include asynchronous tool calls, CI workflows/jobs, builds, deployments, and long-running operations.
3. Never treat queue acceptance, a started process, a successful compile, or an incomplete job list as completion. Obtain and inspect the actual terminal result and relevant logs.
4. Before waiting, pausing, or reaching a response/runtime boundary, update `IMPLEMENTATION_STATUS.md` with exact branch/head SHA, operation and workflow/run/job IDs, URLs, last-observed state/time, finished and pending steps, failure/log details, artifact/checksum state, and the exact next action.
5. Update `ROADMAP.md` when scope, priority, acceptance criteria, or completion changes. Mark only evidence-backed work complete.
6. On the next available execution, reread GODHOOD, ARISE, project instructions, and the checkpoint; re-check remote operation state; resume automatically and continue through the next unfinished task. Do not ask the user to repeat ARISE or approve already-authorized continuation.
7. While a process is active, do useful independent work where safe and return to verify the actual result. Poll sensibly rather than endlessly. If the runtime ends, record the exact checkpoint; do not claim that polling or work continues in the background.
8. Report completed, queued/running, failed, blocked, and unverified states separately. Waiting is an active tracked responsibility, not a reason to abandon the task.

This lifecycle protocol is mandatory for every project and every future task using GODHOOD/ARISE, including non-code work.
