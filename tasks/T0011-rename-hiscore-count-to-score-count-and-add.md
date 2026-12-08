---
id: T0011
owner: "@claude"
session: claude-20261208-fde36e
needs: []
branch: task/T0011-rename-hiscore-count-to-score-count-and-add
worktree: .plan/work/T0011-rename-hiscore-count-to-score-count-and-add
status: active
started_at: "2026-12-08T10:34:03Z"
ended_at: —
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 500.3, input: 64, output: 12561, cache_read: 1836517, cache_write: 55875}
review_status: pending
review_round: 1
review_requested_at: "2026-12-08T10:43:07Z"
---
# T0011: Rename hiscore-count to score-count and add a revision column to games.

## Goals
Rename the `hiscore-count` column and its Java names to `score-count`, as the approved REST and data model specifications require.
Add an integer `revision` column, default 1, to `games` for `ETag` and `If-Match`.
Completion check: `python scripts/devops.py check`
Size estimate: 5 files, 80 lines

### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRanking.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ScoreRankingTest.java

## Task Execution Steps
- [x] **[Read]**      Read docs/specs/data-model-spec.md and the rename decision in docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing tests for `score-count` pruning and the `revision` default of games.
- [x] **[Verify]**    Run the new tests and confirm they fail on the old names.
- [x] **[Implement]** Rename the column, constraint, and Java names; add the `revision` column of games to the schema.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and the schema version note in the data model specification.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  Renamed hiscore-count to score-count in schema.sql, HiscoreRepository, ScoreRanking, and tests; added games.revision INT NOT NULL DEFAULT 1. Decided: schema version stays 1.0.0 (pre-release). devops check passes; DB integration tests skipped (no MariaDB). See validation-proof.md.

- [2026-12-08] **[Read]**
  Read data-model-spec.md (score-count, revision columns already specified) and the rename decision in rest-api-spec.md.

- [2026-12-08] **[Implement]**
  Renamed the tests to score-count and added newGamesStartAtRevisionOne and gamesHaveARevisionColumnDefaultingToOne.

- [2026-12-08] **[Verify]**
  Test compile failed on the old names: cannot find symbol setScoreCount (6 errors), as expected.

- [2026-12-08] **[Implement]**
  Renamed column, constraint, constants, and methods to score-count; added games.revision INT NOT NULL DEFAULT 1.

- [2026-12-08] **[Doc]**
  Added CHANGELOG bullet and the pre-release schema 1.0.0 note to the data model spec.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

