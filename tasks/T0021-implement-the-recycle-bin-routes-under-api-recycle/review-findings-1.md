---
task: T0021
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T14:18:27Z
reviewed_commit: "c27139e"
base_commit: "e2873e7"
branch: task/T0021-implement-the-recycle-bin-routes-under-api-recycle
session: claude-20261208-988bfd
session_agent: claude-code
session_created_at: 2026-12-08T14:17:34Z
---
# Review Findings: Task T0021 (Round 1)

## Summary
The four recycle bin routes meet the task goals and match the REST specification entries.
- `GET /api/recycle-bin` lists only the caller's deleted games and the deleted scores of the caller's live games, newest first, with `deletion-time` and `purge-time` (30-day retention). A score of a deleted game appears only with its game, as the spec says.
- The two `DELETE` item routes return 404 for items the caller cannot see, 403 for a visible item the caller does not own (admin case), 409 `not-deleted` for live items, and a `Purged` body otherwise.
- `DELETE /api/recycle-bin` runs in one transaction (`inTransaction`), accepts an optional `before` with any UTC offset, clamps a later value to now, returns 400 `invalid-parameter` for a malformed value, and a repeat returns zero counts.
- The routes are wired in `HiscoresServer`; the specs and `CHANGELOG.md` are updated.
- Verification: `RecycleBinRoutesTest` ran 28 tests, 0 failures, with `gradlew :server:test --rerun`. `devops test` fast suites passed (Java, webapp, admin, scripts). I did not run the slow MariaDB repository tests: they need Docker or a local MariaDB. The Execution Log records that the implementer ran them on a temporary MariaDB.
- `devops lint` reports one issue: `README.md` links `PLAN.md`, which the worktree lacks because the plan store is ignored by Git. It comes from the environment, not from this change.

## Defects
None

## Process Gaps
- Non-blocking: the Execution Log notes undeclared files touched (`GameRepository`, `HiscoreRepository`, `HiscoreRepositoryIntegrationTest`, `ServerEndToEndTest`, two specs). The change needs them, and the log declares them.
- Non-blocking: the Execution Log entry for the slow repository tests carries no evidence of the test counts.

## Required Rework
None
