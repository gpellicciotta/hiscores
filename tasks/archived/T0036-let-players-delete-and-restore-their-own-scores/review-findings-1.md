---
task: T0036
round: 1
verdict: approved
blocking: 0
reviewer: "@gemini"
reviewed_at: 2026-12-09T20:11:04Z
reviewed_commit: "59a99ba"
base_commit: "8278d79"
branch: task/T0036-let-players-delete-and-restore-their-own-scores
session: antigravity-20261209-b6edc0
session_agent: antigravity
session_created_at: 2026-12-09T20:05:50Z
---
# Review Findings: Task T0036 (Round 1)

## Summary
Approved. Commit `59a99ba` satisfies every goal of T0036:

- Schema `0.2` adds `scores.deleted-by-user-id` (nullable `BIGINT`, index `scores-deleted-by-user-id`, FK `scores-deleted-by-fk` with `ON DELETE SET NULL`) in `setup-db.sql`, `upgrade-db.sql`, `Versions`, `SchemaManager`, and `HiscoreRepository`, setting it on soft-delete and clearing it on restore.
- `ScoreRoutes`, `RecycleBinRoutes`, and `HiscoreRepository` allow signed-in players to delete their own scores (notifying nobody), see/purge/empty scores they deleted themselves on live games, and restore only scores they submitted and deleted themselves, while preserving owner and administrator permissions.
- Batch routes `POST /api/recycle-bin/restore`, `POST /api/recycle-bin/purge`, `POST /api/notifications/read`, and `POST /api/notifications/discard` validate request bodies strictly (up to 200 unique items in request order) and report mixed per-item outcomes without rolling back successful items.
- `docs/specs/rest-api-spec.md`, `docs/specs/data-model-spec.md`, and `CHANGELOG.md` accurately document the schema upgrade, permissions, and batch routes.
- Independent verification passed: `.\gradlew.bat :server:check :server:build --console=plain --rerun-tasks` (exit 0) and `scripts/devops.py check` (exit 0; Markdown lint, Ruff, Checkstyle, Spotless, ESLint, design conformance, webapp 185 unit + 548 E2E, admin 38 unit + 64 E2E, scripts 66 pytest, Gradle build).

## Defects
None.

## Process Gaps
- Non-blocking: `ScoreRoutes.java` class Javadoc (lines 31-32) still states that a score in the recycle bin is visible to the game owner and admins only, without mentioning the self-deleting player.
- Non-blocking: `docs/specs/rest-api-spec.md` formats the `entries` items inline in the `POST /api/recycle-bin/restore` request example and expanded in `POST /api/recycle-bin/purge`.
- Non-blocking: the task Execution Log reports 17 files touched while `git log main..HEAD --stat` reports 18 files (11 declared files plus 7 test files).
- Non-blocking: `MysqlUpgradeIntegrationTest.upgradesAZeroOneDatabaseAndRunsDeleteRestoreAndBatchFlows` compiles and matches repository contracts, but could not execute in this environment because MariaDB/Docker is not installed and `HISCORES_TEST_DB_JDBC_URL` is unset (reported transparently in `validation-proof.md`).

## Required Rework
None.
