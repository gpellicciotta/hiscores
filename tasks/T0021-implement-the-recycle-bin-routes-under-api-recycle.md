---
id: T0021
owner: "@claude"
needs: []
branch: task/T0021-implement-the-recycle-bin-routes-under-api-recycle
worktree: .plan/work/T0021-implement-the-recycle-bin-routes-under-api-recycle
status: active
started_at: "2026-12-08T14:08:30Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0021: Implement the recycle bin routes under /api/recycle-bin

## Goals
Implement list, delete a game for good, delete a score for good, and empty the bin, as the REST specification defines.
List only items the caller owns, with their `purge-time`; empty the bin in one transaction.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinRoutesTest.java

## Task Execution Steps
- [ ] **[Read]**      Read the Recycle Bin entries of docs/specs/rest-api-spec.md and the Recycle Bin Retention section of the data model.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
