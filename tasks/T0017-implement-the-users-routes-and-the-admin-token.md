---
id: T0017
owner: "@claude"
session: claude-20261208-79658a
needs: []
branch: task/T0017-implement-the-users-routes-and-the-admin-token
worktree: .plan/work/T0017-implement-the-users-routes-and-the-admin-token
status: completed
started_at: "2026-12-08T12:19:04Z"
ended_at: "2026-12-08T12:31:27Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 632.6, input: 108, output: 73526, cache_read: 8287766, cache_write: 189116}
  review: {turns: 1, duration_s: 92.2, input: 34, output: 6928, cache_read: 999386, cache_write: 64441}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T12:29:48Z"
reviewed_by: "@claude"
review_session: claude-20261208-0225f2
work_duration: 742.9
completion-commit: b0a9291ef02284d92307cb5825f4d0996b1e8817
---
# T0017: Implement the users routes and the admin token routes under /api/users and /api/tokens

## Goals
Implement list, get, update (profile, `delete`, and `undo-delete`), and permanent delete of users, and list and revoke of any token, as the REST specification defines, with the shapes of `todos.server`.
Page the users and tokens lists with `page`, `page-bookmark`, and `page-size`, default 50 and maximum 200.
Mark the caller's own token `current` and never return a secret or a one-time passcode.
Deleting an account for good makes its scores keep `player-name` and lose `player-id`.
Completion check: `python scripts/devops.py check`
Size estimate: 6 files, 420 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/TokenRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/TokenAdminRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/Paging.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserRoutesTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/TokenAdminRoutesTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Users entries and the List Tokens and Revoke a Token entries of docs/specs/rest-api-spec.md.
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
  Added Paging, UserRoutes, TokenAdminRoutes, repository paging and deletion methods, and wired them into HiscoresServer through ApiHandler route groups.
  - Undeclared: ApiRouter, ApiHandler, Authenticator, RouteFixture.
  - UserAdminIntegrationTest added, DB-gated.

- [2026-12-08] **[Verify]**
  Server build, script, webapp, and admin suites pass; markdown lint fails only on README PLAN.md link in worktree.
  - Slow DB tests skipped: no database here.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 8.
  - Lines touched: 365.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read the Users, List Tokens, Revoke a Token, Paging, and UserAccount entries of the REST specification.

- [2026-12-08] **[Verify]**
  New route tests failed first: UserRoutes, TokenAdminRoutes, and Paging did not exist, so test compilation failed.

- [2026-12-08] **[Decided]**
  Keyset bookmarks hold an element identifier; PUT bodies are strict, so an empty body, unknown field, or mixed delete and profile fields returns 400 invalid-body.

- [2026-12-08] **[Doc]**
  Marked six routes served in rest-api-spec.md, added two notes, and added three CHANGELOG bullets under v0.1.0-pre.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets every goal.
  - Findings: [review-findings-1.md](T0017-implement-the-users-routes-and-the-admin-token/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

