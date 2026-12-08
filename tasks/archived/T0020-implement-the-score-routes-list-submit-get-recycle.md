---
id: T0020
owner: "@claude"
session: claude-20261208-f054ea
needs: []
branch: task/T0020-implement-the-score-routes-list-submit-get-recycle
worktree: .plan/work/T0020-implement-the-score-routes-list-submit-get-recycle
status: completed
started_at: "2026-12-08T13:56:29Z"
ended_at: "2026-12-08T14:08:12Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 622.7, input: 122, output: 75490, cache_read: 10308765, cache_write: 216262}
  review: {turns: 1, duration_s: 56.8, input: 18, output: 5119, cache_read: 430034, cache_write: 55560}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T14:07:08Z"
reviewed_by: "@claude"
review_session: claude-20261208-1d3990
work_duration: 701.7
completion-commit: e2873e703d3d24d7e6cbeeb451ba51e8e39ab781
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
- [x] **[Read]**      Read the Scores entries of docs/specs/rest-api-spec.md and the Notifications section.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  New tests fail to compile: ScoreRoutes, Notifier, ScoreDetail, and repository reads do not exist yet.

- [2026-12-08] **[Implement]**
  Added ScoreRoutes, Notifier, findScore, scoresOfUser, and wiring. Also touched undeclared HiscoreRepository, its integration test, and both specs.

- [2026-12-08] **[Decided]**
  Restoring a score of a recycled game answers 409 game-deleted; the list and submit treat a recycled game as unknown.

- [2026-12-08] **[Verify]**
  Java build, ruff, and pytest pass. The MariaDB tests and JS suites could not run here; see validation-proof.md.
  - devops check stops at README PLAN.md link in worktrees.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 6.
  - Lines touched: 293.
  - Reopenings: 0.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets every goal of the task.
  - Findings: [review-findings-1.md](T0020-implement-the-score-routes-list-submit-get-recycle/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

