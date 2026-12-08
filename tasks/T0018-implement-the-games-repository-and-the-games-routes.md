---
id: T0018
owner: "@claude"
session: claude-20261208-8e2607
needs: []
branch: task/T0018-implement-the-games-repository-and-the-games-routes
worktree: .plan/work/T0018-implement-the-games-repository-and-the-games-routes
status: active
started_at: "2026-12-08T12:31:47Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the Games entries and the Revisions and Deletion conventions of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
