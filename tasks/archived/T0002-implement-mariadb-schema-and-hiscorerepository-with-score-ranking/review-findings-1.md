---
task: T0002
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T07:58:38Z
reviewed_commit: "9c92f69"
base_commit: "5576506"
branch: task/T0002-implement-mariadb-schema-and-hiscorerepository-with-score-ranking
session: claude-20261208-3d1f6a
session_agent: claude-code
session_created_at: 2026-12-08T07:56:03Z
---
# Review Findings: Task T0002 (Round 1)

## Summary
The work meets the goal: an idempotent `schema.sql` with `SchemaInstaller`, and a transactional `HiscoreRepository` with ranking and cutoff pruning.
The design is sound: the game row is locked first, rank is a SQL count, and the insert and prune run in one transaction.
It matches the data model: ordering by score, `achievement-time`, `creation-time`, then `id`; soft-deleted scores are ignored; `hiscore-count` is 3 to 1000.

Checks I ran in the worktree:
- `gradlew :server:test --rerun-tasks`: passed with 0 failures and 0 errors (37 tests across 5 classes, including `ScoreRankingTest` and `SchemaScriptTest`).
- `spotlessCheck`, `checkstyleMain`, and `checkstyleTest`: passed.

I could not run `HiscoreRepositoryIntegrationTest` (the slow suite).
A MariaDB listens on `localhost:3306`, but I have no credentials: `HISCORES_TEST_DB_USER` and `HISCORES_TEST_DB_PASSWORD` are unset, and the login as `hiscores` without a password fails.
I did not search for secrets.
I reviewed the SQL and the integration test by reading them.
The queries, locking, tie handling, and soft-delete handling are consistent with the tests.
I also could not run the Markdown lint, because there is no `.venv` in the worktree.

## Defects
None.

## Process Gaps
- Non-blocking: the `[Verify]` log entry records "Files touched: 2" and "Lines touched: 15", but `git diff main...HEAD` shows 13 files and 999 insertions.
  Correct the figures if the outcome record is meant to describe the whole task.
- Non-blocking: the log says the tests were written before the code but not run red first.
  This deviates from the test-first rule in the global guidelines.
  The log states it openly.
- Non-blocking: the claim that the slow integration tests passed on a local MariaDB 13.0.2 is not independently verified.
  The reviewer environment lacks the database credentials.
  The task owner should keep that run's output as evidence.
- Non-blocking: the spec text at `data-model-spec.md` lines 116-118 ("ties or beats the `N`-th score, store it") reads differently from the implemented rule.
  An equal score with a later `achievement-time` is not stored.
  The new Implementation Notes section documents and explains the decision, and it follows the ordering rules, so no rework is needed.
  A human may later want to reword lines 116-118 to match.

## Required Rework
None.
