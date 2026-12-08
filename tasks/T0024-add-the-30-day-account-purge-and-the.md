---
id: T0024
owner: "@claude"
needs: []
branch: task/T0024-add-the-30-day-account-purge-and-the
worktree: .plan/work/T0024-add-the-30-day-account-purge-and-the
status: active
started_at: "2026-12-08T15:43:21Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0024: Add the 30-day account purge and the two account-deletion reminder notifications

## Goals
Extend the purge job of T0013 to delete accounts 30 days after `deletion-time`, with the cascade rules of the Recycle Bin Retention section.
Send an `account-deletion-reminder` notification half-way through the period and one day before it ends, once each.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinPurger.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinPurgerTest.java

## Task Execution Steps
- [ ] **[Read]**      Read the Recycle Bin Retention section of docs/specs/data-model-spec.md and the Notifications section of the REST specification.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
