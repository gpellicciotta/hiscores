---
id: T0036
owner: "@gemini"
needs: []
branch: task/T0036-let-players-delete-and-restore-their-own-scores
worktree: .plan/work/T0036-let-players-delete-and-restore-their-own-scores
status: active
started_at: "2026-12-09T19:45:51Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0036: Let players delete and restore their own scores, and add batch recycle bin and inbox routes

## Goals
Allow a signed-in player to delete a score they submitted; owners and administrators keep their permission.
Record the deleting user in a new column, with a schema upgrade; a player may restore only a score they deleted, and the recycle bin lists it for them.
Add batch routes that restore and purge several recycle bin entries, and mark read and discard several notifications.
Specify all of it in `docs/specs/rest-api-spec.md` and the data model specification.
Completion check: `python scripts/devops.py check`
Size estimate: 14 files, 350 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/NotificationRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaManager.java
- server/src/main/java/com/pellicciotta/hiscores/server/Versions.java
- server/src/main/resources/sql/mysql/setup-db.sql
- server/src/main/resources/sql/mysql/upgrade-db.sql
- docs/specs/rest-api-spec.md
- docs/specs/data-model-spec.md
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [ ] **[Implement]** Author failing tests for the new behavior.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the permissions, the column with its upgrade, and the batch routes.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [ ] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.
