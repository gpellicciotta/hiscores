---
id: T0036
owner: "@gemini"
session: antigravity-20261209-730e8a
needs: []
branch: task/T0036-let-players-delete-and-restore-their-own-scores
worktree: .plan/work/T0036-let-players-delete-and-restore-their-own-scores
status: completed
started_at: "2026-12-09T19:45:51Z"
ended_at: "2026-12-09T20:11:07Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 1183.4, input: 490367, output: 99388, cache_read: 26316187}
  review: {turns: 1, duration_s: 311.1, input: 229475, output: 20173, cache_read: 4075788}
review_status: approved
review_round: 1
review_requested_at: "2026-12-09T20:05:48Z"
reviewed_by: "@gemini"
review_session: antigravity-20261209-b6edc0
work_duration: 1515.4
completion-commit: 5f7b89c02d481f23c3435c2cd4892cc163ff9558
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
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the permissions, the column with its upgrade, and the batch routes.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-09] **[Implement]**
  Implemented schema 0.2 deleting-user tracking, player score delete/restore permissions, and four batch routes.
  - Added deleted-by-user-id column and 0.1-to-0.2 upgrade script.
  - Added batch restore, purge, read, and discard routes.
  - Updated 7 existing server test files for TDD coverage.

- [2026-12-09] **[Doc]**
  Updated REST API spec, data model spec, and CHANGELOG.md for schema 0.2 and new routes.

- [2026-12-09] **[Verify]**
  Passed full devops.py check and Gradle build; no UI files changed so screenshots do not apply.
  - Java tests, Checkstyle, Spotless, and Gradle build passed.
  - Webapp 185+548, Admin 38+64, scripts 66, and lint-markdown passed.
  - MariaDB slow tests skipped without HISCORES_TEST_DB_JDBC_URL.

- [2026-12-09] **[Verify]**
  Size note: 10 declared server/SQL/spec files plus 7 test files cannot merge separately. Recorded task outcomes.
  - Files touched: 17.
  - Lines touched: 1385.
  - Reopenings: 0.

- [2026-12-09] **[Read]**
  Reviewed UI review decisions, Todos recycle bin and inbox baselines, and existing Hiscores server code and specifications.

- [2026-12-09] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-09] **[Review]**
  Round 1 approved by @gemini: Approved.
  - Findings: [review-findings-1.md](T0036-let-players-delete-and-restore-their-own-scores/review-findings-1.md).

- [2026-12-09] **[Complete]**
  Task completed successfully.

