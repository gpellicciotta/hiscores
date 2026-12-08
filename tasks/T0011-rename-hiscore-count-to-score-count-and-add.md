---
id: T0011
owner: "@claude"
needs: []
branch: task/T0011-rename-hiscore-count-to-score-count-and-add
worktree: .plan/work/T0011-rename-hiscore-count-to-score-count-and-add
status: active
started_at: "2026-12-08T10:34:03Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read docs/specs/data-model-spec.md and the rename decision in docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing tests for `score-count` pruning and the `revision` default of games.
- [ ] **[Verify]**    Run the new tests and confirm they fail on the old names.
- [ ] **[Implement]** Rename the column, constraint, and Java names; add the `revision` column of games to the schema.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and the schema version note in the data model specification.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
