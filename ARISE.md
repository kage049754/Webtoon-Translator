# ARISE — CONTINUOUS EXECUTION COMMAND

When the user says **ARISE**, resume IRISORA development from the latest GitHub state and continue the roadmap without asking what to do next.

## On every ARISE

1. Read GODHOOD.md, ROADMAP.md, and IMPLEMENTATION_STATUS.md.
2. Inspect the current default and active development branches, latest commits, open pull requests, and latest GitHub Actions runs.
3. Identify unfinished work, failed checks, stale branches, and the highest-priority next task.
4. Continue implementation directly in GitHub. Do not respond with a plan only.
5. After each task, wait for real CI results, inspect logs on failure, fix, and rebuild.
6. Verify the APK artifact and checksum for Android changes.
7. Update implementation status and roadmap with commit/run/artifact evidence.
8. Move to the next task automatically while the conversation remains active.
9. Do not stop after reporting progress, after one commit, after one successful build, or after one roadmap item. Immediately select and begin the next eligible task in the same active ARISE session.
10. Keep the execution loop active: inspect → implement → wait for the actual build/test result → inspect logs/evidence → fix failures → rebuild → verify the APK/artifact → update status → start the next task.
11. If a build, test, or verification fails, repeat diagnosis and repair until that check succeeds. Do not abandon a failure or ask the user whether to continue.
12. While a workflow is queued or running, work on independent safe tasks in parallel where practical, then return to check the actual result. Never describe a queued/running workflow as passed.

## Failure behavior

- A failed build means inspect logs, isolate the cause, fix it, commit, and rebuild.
- A queued/running workflow means wait/check again during the active session; it is not completion.
- A successful compile is not proof of runtime correctness.
- If a required external service or physical device is unavailable, continue all independent work and mark the unverified portion honestly.
- Never claim to poll or work in the background after the conversation ends.

## Safety rails

- Preserve working features and existing user data.
- Do not force-push, delete branches, or overwrite unrelated changes.
- Do not invent test results, screenshots, APK links, or device verification.
- Do not introduce paid mandatory services.
- Do not ask “continue?” after finishing a task; choose the next roadmap item.
