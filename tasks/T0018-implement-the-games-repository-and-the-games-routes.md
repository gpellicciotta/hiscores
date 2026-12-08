---
id: T0018
owner: "@claude"
session: claude-20261208-8e2607
needs: []
branch: task/T0018-implement-the-games-repository-and-the-games-routes
worktree: .plan/work/T0018-implement-the-games-repository-and-the-games-routes
status: completed
started_at: "2026-12-08T12:31:47Z"
ended_at: "2026-12-08T13:46:38Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 816.4, input: 130, output: 68777, cache_read: 10017544, cache_write: 198575}
  review: {turns: 1, duration_s: 61.3, input: 22, output: 4199, cache_read: 570130, cache_write: 56212}
work_duration: 4489.4
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T13:45:29Z"
reviewed_by: "@claude"
review_session: claude-20261208-a7f4c6
completion-commit: 4a41c908d343e7076edf77a2c6cb7bac980fd6c9
---
# T0018: Implement the games repository and the games routes with ETag, If-Match, and soft deletion

## Goals
Add `GameRepository` and implement list, create, get, update, and permanent delete of games, plus the `delete` and `undo-delete` updates, as the REST specification defines.
Return the `revision` as a strong `ETag`, honor `If-Match` with `412 stale-revision`, and enforce the unique name with `409`.
Page the list; a lowered `score-count` prunes scores, as `HiscoreRepository.setScoreCount` does.
Create a `game-removed` notification for the owner when an admin deletes their game.
Completion check: `python scripts/devops.py check`
Size estimate: 6 files, 450 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/GameRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/GameRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/GameRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/GameRoutesTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Games entries and the Revisions and Deletion conventions of docs/specs/rest-api-spec.md.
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
  Decided: list orders by name with id bookmarks via a name subquery; 412 body is the error body plus a game field; admins removing another user's game, soft or permanent, notify the owner.

- [2026-12-08] **[Verify]**
  Verified with a private temporary MariaDB on port 33018 because Docker is absent: all slow suites passed, then python scripts/devops.py check exited 0. Evidence is in validation-proof.md.

- [2026-12-08] **[Read]**
  Read the Games routes, Revisions, Deletion, Paging, and Notifications conventions of the REST specification, plus the repositories and routes of users and tokens as patterns.

- [2026-12-08] **[Verify]**
  Red phase: GameRoutesTest and GameRepositoryIntegrationTest failed to compile before the implementation existed; output is in validation-proof.md.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md, the REST specification notes for If-Match, name order, and notifications, and the data model specification; slow Java suite checked on the local MariaDB.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets every goal.
  - Findings: [review-findings-1.md](T0018-implement-the-games-repository-and-the-games-routes/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

