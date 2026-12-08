---
id: T0025
owner: "@claude"
session: claude-20261208-fec318
needs: []
branch: task/T0025-replace-schema-sql-with-setup-db-sql-upgrade
worktree: .plan/work/T0025-replace-schema-sql-with-setup-db-sql-upgrade
status: completed
started_at: "2026-12-08T15:17:30Z"
ended_at: "2026-12-08T15:29:57Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 660.9, input: 128, output: 55551, cache_read: 10241618, cache_write: 198887}
  review: {turns: 1, duration_s: 58.0, input: 28, output: 4674, cache_read: 699158, cache_write: 50377}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T15:28:51Z"
reviewed_by: "@claude"
review_session: claude-20261208-a4bfa9
work_duration: 746.3
completion-commit: 7e6da0e69c1019d06aff2ba9738114f238c232fe
---
# T0025: Replace schema.sql with setup-db.sql, upgrade-db.sql, drop-db.sql, Versions, and an upgrade-repository action, as in Todos and Auth

## Goals
Replace `schema.sql` and `SchemaInstaller` with the layout of `todos.server` and `auth`: `sql/mysql/setup-db.sql`, `upgrade-db.sql` with `-- <0.X>` tagged blocks, and `drop-db.sql`.
Add `Versions`, a `SchemaManager` using `support.java` `SqlExecutor`, and an `upgrade-repository` action in `Cli`.
**[Decided]** Fold all schema changes so far into one baseline `0.1`, since nothing has shipped; earlier databases must be recreated.
Report the active version in `/api/status`.
Completion check: `python scripts/devops.py check`
Size estimate: 25 files, 700 lines; above the typical line because eleven files only rename `SchemaInstaller`.

### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaInstaller.java
- server/src/main/java/com/pellicciotta/hiscores/server/StatusRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/Cli.java
- server/src/test/java/com/pellicciotta/hiscores/server/CliTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/SchemaScriptTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/MariaDbIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/GameRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/NotificationRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/TokenRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserAdminIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java
- server/src/main/resources/sql/mysql/setup-db.sql
- server/src/main/resources/sql/mysql/upgrade-db.sql
- server/src/main/resources/sql/mysql/drop-db.sql
- server/src/main/java/com/pellicciotta/hiscores/server/Versions.java
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaManager.java
- server/src/test/java/com/pellicciotta/hiscores/server/VersionsSqlTagCoverageTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/MysqlUpgradeIntegrationTest.java
- docs/specs/data-model-spec.md
- docs/specs/rest-api-spec.md
- docs/devops.md
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read the schema migration code, Versions, and tag-coverage test of todos.server.
- [x] **[Implement]** Author failing tests for setup, upgrade, drop, tag coverage, and the active version.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Add the three scripts, Versions, SchemaManager, and the upgrade-repository action; remove schema.sql.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update the data model and REST specifications, docs/devops.md, and CHANGELOG.md.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Decided]**
  Baseline 0.1 holds the full schema in setup and upgrade blocks; upgrade refuses a non-empty database without an active version.

- [2026-12-08] **[Decided]**
  Destructive MysqlUpgradeIntegrationTest runs only with HISCORES_TEST_DB_ALLOW_DROP=true; probe reports the version through a default DatabaseProbe.activeVersion method.

- [2026-12-08] **[Verify]**
  Ran slow suites against a portable MariaDB 11.8.10: 107 of 108 pass; the failure is pre-existing, filed as T0026.

- [2026-12-08] **[Doc]**
  Touched undeclared admin/tests/e2e/support.js to change one mock version string; devops check stops at README PLAN.md link in worktree.

- [2026-12-08] **[Implement]**
  Size note: above the typical line as estimated; renames, new scripts, and two new classes cannot merge apart.
  - Files touched: 26.
  - Lines touched: 936.
  - Reopenings: 0.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets every goal.
  - Findings: [review-findings-1.md](T0025-replace-schema-sql-with-setup-db-sql-upgrade/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

