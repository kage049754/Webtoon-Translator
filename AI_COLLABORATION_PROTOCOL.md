# AI Collaboration Protocol

## Roles

- **ChatGPT:** primary implementer, repository maintainer for this task, test/build operator and final verifier.
- **LMArena:** independent challenger/reviewer. It should question assumptions, OCR/language decisions, UI behavior, performance and edge cases.
- **ChatGPT:** evaluates the challenge, decides which findings are valid, implements fixes and verifies them with repository evidence.
- **Manus:** removed from the collaboration workflow by the user's decision.

## Source of truth

- GitHub branch, commits, pull request, workflow logs and uploaded artifacts are authoritative.
- Review feedback must identify the affected file/line, a reproducible scenario and the expected behavior.
- Do not claim an external reviewer participated unless its feedback is actually available.

## Current-session limitation

No LMArena connector is available in this ChatGPT session, so an independent LMArena review cannot be initiated or polled here. ChatGPT continues implementation and verification without pretending that LMArena reviewed the changes. If LMArena feedback is later supplied, evaluate it against the current branch and add valid findings to the roadmap/tests.
