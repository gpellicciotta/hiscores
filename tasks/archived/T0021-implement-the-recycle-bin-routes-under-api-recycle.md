---
id: T0021
owner: "@claude"
session: claude-20261208-f56aad
needs: []
branch: task/T0021-implement-the-recycle-bin-routes-under-api-recycle
worktree: .plan/work/T0021-implement-the-recycle-bin-routes-under-api-recycle
status: completed
started_at: "2026-12-08T14:08:30Z"
ended_at: "2026-12-08T14:18:30Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 526.4, input: 112, output: 49639, cache_read: 7506068, cache_write: 167014}
  review: {turns: 1, duration_s: 49.7, input: 22, output: 3618, cache_read: 513189, cache_write: 41391}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T14:17:33Z"
reviewed_by: "@claude"
review_session: claude-20261208-988bfd
work_duration: 598.8
completion-commit: 684bdba06c7c8fb106ceac708fa82f2ec387dfa9
---
# T0021: Implement the recycle bin routes under /api/recycle-bin

## Goals
Implement list, delete a game for good, delete a score for good, and empty the bin, as the REST specification defines.
List only items the caller owns, with their `purge-time`; empty the bin in one transaction.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinRoutesTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Recycle Bin entries of docs/specs/rest-api-spec.md and the Recycle Bin Retention section of the data model.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Implement]**
  Added RecycleBinRoutes plus repository methods; undeclared files touched: GameRepository, HiscoreRepository, HiscoreRepositoryIntegrationTest, ServerEndToEndTest, two specs.

- [2026-12-08] **[Verify]**
  Slow repository tests ran on a temporary local MariaDB; Docker is absent. Stopped it via mariadb-admin shutdown.
  - devops check exit 0 needed a temporary PLAN.md.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 7.
  - Lines touched: 245.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read the recycle bin routes of the REST specification and the retention rules of the data model.

- [2026-12-08] **[Doc]**
  Marked the four recycle bin routes as served, added a data model note, and added the changelog entry.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The four recycle bin routes meet the task goals and match the REST specification entries.
  - Findings: [review-findings-1.md](T0021-implement-the-recycle-bin-routes-under-api-recycle/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

