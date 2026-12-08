---
id: T0013
owner: "@claude"
needs: []
branch: task/T0013-add-recycle-bin-repository-operations-soft-delete-restore
worktree: .plan/work/T0013-add-recycle-bin-repository-operations-soft-delete-restore
status: active
started_at: "2026-12-08T10:44:48Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0013: Add recycle bin repository operations: soft delete, restore with re-ranking, purge, and 30-day job.

## Goals
Add repository operations to move a game or score to the recycle bin, restore them, and delete them for good, as the data model specification defines.
Restoring a score re-ranks it and reports when it no longer places; a purge job deletes items 30 days after `deletion-time`.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 400 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinPurger.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinPurgerTest.java

## Task Execution Steps
- [ ] **[Read]**      Read the Recycle Bin Retention section of docs/specs/data-model-spec.md.
- [ ] **[Implement]** Author failing tests for soft delete, restore, does-not-place, purge, and the 30-day job.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Add the operations to HiscoreRepository and write RecycleBinPurger.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
