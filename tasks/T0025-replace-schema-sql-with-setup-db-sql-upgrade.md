---
id: T0025
owner: "@claude"
needs: []
branch: task/T0025-replace-schema-sql-with-setup-db-sql-upgrade
worktree: .plan/work/T0025-replace-schema-sql-with-setup-db-sql-upgrade
status: active
started_at: "2026-12-08T15:17:30Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the schema migration code, Versions, and tag-coverage test of todos.server.
- [ ] **[Implement]** Author failing tests for setup, upgrade, drop, tag coverage, and the active version.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Add the three scripts, Versions, SchemaManager, and the upgrade-repository action; remove schema.sql.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update the data model and REST specifications, docs/devops.md, and CHANGELOG.md.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
