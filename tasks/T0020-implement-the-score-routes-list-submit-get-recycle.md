---
id: T0020
owner: "@claude"
needs: []
branch: task/T0020-implement-the-score-routes-list-submit-get-recycle
worktree: .plan/work/T0020-implement-the-score-routes-list-submit-get-recycle
status: active
started_at: "2026-12-08T13:56:29Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0020: Implement the score routes: list, submit, get, recycle, restore, and the scores of a user

## Goals
Implement the Scores entries of the REST specification on `HiscoreRepository`: ranked list with `limit`, submit with `201` or `202 Accepted` when it does not place, get, move to the recycle bin, restore, and the paged scores of one user.
Accept a submission with an `add-score` token, or a session token together with `X-Add-Score-Token`.
Create `score-submitted` (merging unread ones per game) and `score-removed` notifications as the Notifications section defines.
Report a restore that no longer places as `409` and leave the score deleted.
Completion check: `python scripts/devops.py check`
Size estimate: 6 files, 450 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/Notifier.java
- server/src/test/java/com/pellicciotta/hiscores/server/ScoreRoutesTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java

## Task Execution Steps
- [ ] **[Read]**      Read the Scores entries of docs/specs/rest-api-spec.md and the Notifications section.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
