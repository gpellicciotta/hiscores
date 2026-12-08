---
task: T0011
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T10:44:22Z
reviewed_commit: "35e245c"
base_commit: "3289056"
branch: task/T0011-rename-hiscore-count-to-score-count-and-add
session: claude-20261208-1d9d64
session_agent: claude-code
session_created_at: 2026-12-08T10:43:12Z
---
# Review Findings: Task T0011 (Round 1)

## Summary
The work meets both goals.
- **Rename:** `hiscore-count` became `score-count` in the schema column, the check constraint (`games-score-count-range`), `HiscoreRepository` (constants, `setScoreCount`, SQL, messages), `ScoreRanking`, and the tests. A grep finds no leftover `hiscore-count`, `hiscoreCount`, or `HISCORE_COUNT` outside the CHANGELOG and spec history notes and one negative assertion in `SchemaScriptTest`.
- **Revision column:** `games.revision INT NOT NULL DEFAULT 1` was added and matches `data-model-spec.md` (line 108).
- **Tests:** `SchemaScriptTest` has new assertions for the rename and the revision default. `HiscoreRepositoryIntegrationTest` has `newGamesStartAtRevisionOne`.
- **TDD evidence:** The log and `validation-proof.md` record a failing compile on the old names before the change.
- **Docs:** CHANGELOG and the data model spec are updated.

My own runs:
- `python scripts/devops.py test`: Java unit tests, 6 webapp tests, and 25 script tests passed.
- `python scripts/devops.py check`: failed in my run only on `README.md` linking `PLAN.md`. `PLAN.md` is git-ignored (`.gitignore:37`) and absent from the worktree, so the failure is environmental, not caused by this change. The task's validation proof discloses it.

## Defects
None.

## Process Gaps
- **DB tests not run.** `HiscoreRepositoryIntegrationTest`, including the new `newGamesStartAtRevisionOne`, was skipped because no MariaDB was available. The revision default and the renamed SQL are verified only by the `SchemaScriptTest` text assertions and by compilation. The skip is disclosed. A run against MariaDB before release would confirm the SQL.
- **Declared Files drift.**
  - `ScoreRankingTest.java` is declared but unchanged.
  - `SchemaScriptTest.java`, `CHANGELOG.md`, and `docs/specs/data-model-spec.md` were changed but not declared.
  - The diff is 7 files against an estimate of 5.
- **Unsatisfied `check` in a fresh worktree.** `devops check` passes only after `PLAN.md` is temporarily copied in. This is a pre-existing project issue (README link to an ignored file). Consider fixing the link or the lint configuration in a separate task.

## Required Rework
None.
