---
id: T0022
owner: "@claude"
needs: []
branch: task/T0022-implement-the-notification-routes-under-api-notifications
worktree: .plan/work/T0022-implement-the-notification-routes-under-api-notifications
status: active
started_at: "2026-12-08T14:18:51Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the Notifications entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
