---
task: T0013
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T10:52:15Z
reviewed_commit: "8318a58"
base_commit: "d6eab88"
branch: task/T0013-add-recycle-bin-repository-operations-soft-delete-restore
session: claude-20261208-b0379d
session_agent: claude-code
session_created_at: 2026-12-08T10:50:59Z
---
# Review Findings: Task T0013 (Round 1)

## Summary
The work meets the goals. `HiscoreRepository` gains `softDeleteScore`, `restoreScore`, `softDeleteGame`, `restoreGame`, `purgeScore`, `purgeGame` and `purgeExpired`. `RecycleBinPurger` runs the purge hourly with a 30-day retention. It matches the Recycle Bin Retention section of `data-model-spec.md`:
- Restoring a score re-ranks it, prunes the lowest score beyond `score-count`, and returns `placed = false` with the rank when it no longer places.
- Game purge removes the game's scores and its `add-score` tokens only.
- Each expired item is purged in its own transaction with a `deletion-time <= cutoff` guard, so a restore that wins the race keeps its item.

I read all SQL against `schema.sql` and found no defects: rank counting, tie order, locking order, UTC timestamp binding, and the `COALESCE(?, ...)` cutoff guard. The change adds tests for each operation and the purger. It also updates CHANGELOG.md and the spec implementation notes.

Verification I ran:
- `./gradlew check` in the worktree: BUILD SUCCESSFUL (compile, checkstyle, spotless, unit tests; tasks up-to-date from the worker's run).
- The integration test class is `@Tag("slow")` and skips without `HISCORES_TEST_DB_JDBC_URL`. This machine has no Docker, `mysql`, `mariadb` or `mariadbd`, so I could not execute it either.
- `python scripts/devops.py check` fails only at `lint-markdown`: README.md:41 links to `PLAN.md`, which exists in the main checkout but not in this worktree. The failure is a worktree artifact, unrelated to the diff (`git diff main...HEAD -- README.md` is empty).

## Defects
None.

## Process Gaps
- Non-blocking: the new SQL (`rankOfStored`, `purgeGameRow`'s `JSON_VALUE` token delete, the `COALESCE` cutoff guards) has never run against MariaDB. The 15 new integration tests were skipped by both worker and reviewer. Run `HiscoreRepositoryIntegrationTest` against the local MariaDB container (`python scripts/devops.py server start`, then set `HISCORES_TEST_DB_JDBC_URL`) before relying on it. The worker logged this honestly.
- Non-blocking: the `[Verify]` step "confirm every suite passes" is ticked although the Execution Log records that `devops check` failed on the README `PLAN.md` link. The cause is the worktree, not the change, but the log should say so explicitly.
- Non-blocking: Execution Log entries are out of chronological order. The "Read", "Implement" and "Verify" entries appear after the outcome entry.
- Non-blocking: `JSON_VALUE(data, '$."game-id"')` assumes a token `data` layout that no code writes yet (add-score token creation is planned). The spec note records the assumption, but the token-creation task must keep that shape.
- Non-blocking: `HiscoreRepositoryIntegrationTest.deletionTime` has a line over 120 characters with fully qualified `java.sql.Timestamp`, `java.util.Calendar` and `java.util.TimeZone`. Import them instead.

## Required Rework
None.
