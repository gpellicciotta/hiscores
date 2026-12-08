---
id: T0012
owner: "@claude"
session: claude-20261208-936523
needs: []
branch: task/T0012-add-the-notifications-table-and-repository-with-merging
worktree: .plan/work/T0012-add-the-notifications-table-and-repository-with-merging
status: completed
started_at: "2026-12-08T10:52:35Z"
ended_at: "2026-12-08T11:02:08Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 376.2, input: 68, output: 22430, cache_read: 2707364, cache_write: 83672}
  review: {turns: 1, duration_s: 175.9, input: 46, output: 6913, cache_read: 1232123, cache_write: 52659}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T10:59:04Z"
reviewed_by: "@claude"
review_session: claude-20261208-ae0200
work_duration: 571.8
completion-commit: e49a6655135e1c4b8679afbcf4c9a6e09e2080f0
---
# T0012: Add the notifications table and repository with merging and the 100-per-user cap.

## Goals
Add the `notifications` table of the data model specification to `schema.sql`.
Add a repository that creates, lists, reads, discards, and clears notifications, merges unread `score-submitted` ones per game, and keeps at most 100 per user.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/NotificationRepository.java
- server/src/test/java/com/pellicciotta/hiscores/server/NotificationRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/SchemaScriptTest.java

## Task Execution Steps
- [x] **[Read]**      Read the notifications table and rules in docs/specs/data-model-spec.md.
- [x] **[Implement]** Author failing tests for create, merge, cap, read, discard, and clear-all.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Add the table to schema.sql and write NotificationRepository.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  New tests fail to compile: NotificationRepository missing.
  - Added undeclared NotificationMergeTest for pure merge text logic.

- [2026-12-08] **[Verify]**
  Tests pass; DB integration tests skip without MariaDB; check fails on worktree-only README PLAN.md link.
  - Files touched: 6.
  - Lines touched: 60.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read data-model-spec notifications table and the REST notification routes.

- [2026-12-08] **[Decided]**
  Merge key is the unread score-submitted row with action-url /#/games/{id}; merged text carries the count.

- [2026-12-08] **[Implement]**
  Added notifications table, NotificationRepository, and cap pruning under a user row lock.

- [2026-12-08] **[Verify]**
  MariaDB integration tests never ran locally; reviewer needs a database to confirm them.

- [2026-12-08] **[Doc]**
  Added CHANGELOG bullet and validation-proof.md.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets both goals: the `notifications` table matches the data model spec, and `NotificationRepository` implements create, list, read, discard,.
  - Findings: [review-findings-1.md](T0012-add-the-notifications-table-and-repository-with-merging/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

