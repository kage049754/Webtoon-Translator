# Webtoon Translator Roadmap

This roadmap follows the Godhood upgrade on PR #88. Work stays on GitHub. The milestones below are proposed gates and should be refined after collecting baseline measurements.

## 1. Establish an Android validation baseline

- Add Android instrumentation tests for overlay layout, scan-area coordinates, settings persistence and cancellation.
- Run a representative Android emulator in a separate GitHub Actions job. Check permission flows and capture where the emulator supports them.
- Cover portrait and landscape transitions, process shutdown and repeated scans.
- Record the Android API level and emulator configuration with each result.

**Exit gate** — The debug build, lint, unit tests and supported instrumentation tests pass. Document emulator limitations and any checks requiring a physical device.

## 2. Build an OCR evaluation suite

- Generate original synthetic comic panels with known text and bounding boxes for Korean, Japanese, Chinese and Latin scripts.
- Include small text, vertical lettering, low contrast, adjacent bubbles and long strips.
- Measure character error rate, missed regions, duplicate regions and grouping accuracy.
- Save reproducible baseline reports as GitHub Actions artifacts.

**Exit gate** — Each supported script has a repeatable baseline and representative failure examples. Set accuracy targets after reviewing the baseline.

## 3. Measure translation quality and reliability

- Use a curated set of original dialogue and expected terminology for regression checks.
- Measure response coverage, glossary consistency, latency and fallback frequency.
- Test provider parsing and simulated timeouts without requiring live credentials in routine CI.
- Use optional provider runs for quality evaluation when credentials and budget are available.

**Exit gate** — Regressions in parsing, terminology and fallback behavior are visible in CI. Human review covers tone and natural phrasing.

## 4. Profile and optimize

- Measure scan latency, memory and CPU for manual and live scanning.
- Compare Fast, Balanced and Quality on the same fixture set.
- Track full versus partial scans and recovery after scrolling or rotation.
- Tune thresholds using measurements and retain full-scan fallbacks.

**Exit gate** — Publish baseline and comparison results. Agree on performance budgets from measurements and investigate regressions before release.

## 5. Improve reading experience

- Evaluate vertical text, bubble boundaries and overlay placement on representative layouts.
- Add clearer per-scan feedback for missing models, unreadable text and provider failures.
- Consider an editable translation preview and per-series glossaries after validating the core workflow.

**Exit gate** — Review representative screenshots and confirm that controls remain usable during scanning and cancellation.

## 6. Prepare a release

- Review PR #88 and resolve any remaining build or device issues.
- Verify a release candidate on representative devices and document known limitations.
- Prepare release notes, installation guidance and versioned artifacts.
- Publish a release only after the release scope is approved.

## Working cadence

For each round, select a measurable improvement, implement it on the review branch, run GitHub Actions and update Godhood with the result. Keep the GitHub-only rule in force. Device and provider quality claims require evidence beyond a successful build.
