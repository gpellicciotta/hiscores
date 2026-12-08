---
id: T0022
owner: "@claude"
session: claude-20261208-1570bf
needs: []
branch: task/T0022-implement-the-notification-routes-under-api-notifications
worktree: .plan/work/T0022-implement-the-notification-routes-under-api-notifications
status: completed
started_at: "2026-12-08T14:18:51Z"
ended_at: "2026-12-08T14:26:22Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 373.1, input: 86, output: 27856, cache_read: 4479842, cache_write: 117570}
  review: {turns: 1, duration_s: 50.8, input: 22, output: 2964, cache_read: 457189, cache_write: 32271}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T14:25:24Z"
reviewed_by: "@claude"
review_session: claude-20261208-2ee589
work_duration: 450.0
completion-commit: 66427be627bbf687df7bb64e6119ce5fe5716922
---
# T0022: Implement the notification routes under /api/notifications

## Goals
Implement list, mark as read, discard, and discard all, as the REST specification defines.
A caller sees and changes only their own notifications; an unknown or foreign id returns `404`.
Completion check: `python scripts/devops.py check`
Size estimate: 3 files, 250 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/NotificationRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/NotificationRoutesTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Notifications entries of docs/specs/rest-api-spec.md.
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
  Added NotificationRoutes with a Store, wired into HiscoresServer; 17 tests, including the running server, pass.
  - Undeclared: ServerEndToEndTest route list, spec, CHANGELOG.

- [2026-12-08] **[Verify]**
  Full check passes; MariaDB integration tests skip without HISCORES_TEST_DB_JDBC_URL.
  - Temp PLAN.md and npm install needed in worktree.

- [2026-12-08] **[Read]**
  Read the Notifications entries of the REST spec and the existing NotificationRepository and RecycleBinRoutes.

- [2026-12-08] **[Implement]**
  Authored NotificationRoutesTest first: 16 route tests plus one running-server test.

- [2026-12-08] **[Verify]**
  Confirmed the new tests failed: NotificationRoutes did not exist, so compilation failed.

- [2026-12-08] **[Doc]**
  Marked the four routes served in the REST spec and added a CHANGELOG bullet under v0.1.0-pre.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 3.
  - Lines touched: 48.
  - Reopenings: 0.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The four routes (list, mark as read, discard, clear-all) match the REST spec and the task goals.
  - Findings: [review-findings-1.md](T0022-implement-the-notification-routes-under-api-notifications/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

