---
id: T0012
owner: "@claude"
needs: []
branch: task/T0012-add-the-notifications-table-and-repository-with-merging
worktree: .plan/work/T0012-add-the-notifications-table-and-repository-with-merging
status: active
started_at: "2026-12-08T10:52:35Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the notifications table and rules in docs/specs/data-model-spec.md.
- [ ] **[Implement]** Author failing tests for create, merge, cap, read, discard, and clear-all.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Add the table to schema.sql and write NotificationRepository.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
