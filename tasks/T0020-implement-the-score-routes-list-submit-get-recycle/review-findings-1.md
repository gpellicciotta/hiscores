---
task: T0020
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T14:08:09Z
reviewed_commit: "ff5a48d"
base_commit: "82535c1"
branch: task/T0020-implement-the-score-routes-list-submit-get-recycle
session: claude-20261208-1d3990
session_agent: claude-code
session_created_at: 2026-12-08T14:07:09Z
---
# Review Findings: Task T0020 (Round 1)

## Summary
The work meets every goal of the task.
`ScoreRoutes` serves all six Scores entries of the REST spec: ranked list with `limit`, submit (`201`, or `202 Accepted` with `status`, `rank`, `score-count` when the score does not place), get, delete, restore, and the paged scores of a user.
Submit accepts an `add-score` Bearer token, or a session plus `X-Add-Score-Token`, and enforces 401, 403, and 400 as the spec states.
`Notifier` creates `score-submitted` (merged per game through `addScoreSubmitted`, skipped for the owner's own scores) and `score-removed` (only for a registered player other than the caller).
A restore that no longer places answers `409 does-not-place` and leaves the score deleted.
I read the routes, repository, notifier, wiring, and spec changes and found no correctness defects.
`./gradlew --offline check` passes (Spotless, Checkstyle, unit and slow tests; 0 failures, 0 errors).
The new tests cover both token styles, placement, `202`, delete, restore, does-not-place, limit bounds, score-range edges, paging, and an end-to-end run through the server.
The `REST API` and data model specs and the changelog are updated, and the `409 game-deleted` addition is recorded as a **[Decided]** entry.

## Defects
None.

## Process Gaps
- Non-blocking: the SQL of `findScore` and `scoresOfUser` (and their integration tests) did not run, because no MariaDB or Docker was available here or in the implementer's session.
  I read both queries and found nothing wrong (the `ROW_NUMBER()` window, the column indexes, and the null handling of `player-id`).
  Run `HiscoreRepositoryIntegrationTest` against a real MariaDB before the next release.
- Non-blocking: `scoresOfUser` ranks every score of every game in a derived table before it filters by `player-id`.
  This is correct, but it scans the whole `scores` table per request; consider filtering the ranked rows by the games the user has scores in.
- Non-blocking: the recorded outcome of "6 files, 293 lines" does not match the diff, which shows 10 files and 1724 lines (the declared files plus `HiscoreRepository`, its integration test, both specs, and the changelog).
  The Execution Log notes the undeclared files, but the totals understate the work.
- Non-blocking: `python scripts/devops.py check` stops at the `README.md` link to the ignored `PLAN.md` in a worktree, and the web app and Admin Console suites did not run (no `node_modules` or `package-lock.json`).
  The proof file states this openly and the change touches no JavaScript; I re-ran the Java stage independently.

## Required Rework
None.
