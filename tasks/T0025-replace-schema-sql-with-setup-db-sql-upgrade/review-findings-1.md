---
task: T0025
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T15:29:54Z
reviewed_commit: "2f70b55"
base_commit: "22ce0d9"
branch: task/T0025-replace-schema-sql-with-setup-db-sql-upgrade
session: claude-20261208-a4bfa9
session_agent: claude-code
session_created_at: 2026-12-08T15:28:52Z
---
# Review Findings: Task T0025 (Round 1)

## Summary
The work meets every goal. `schema.sql` and `SchemaInstaller` are gone, with no stale references outside the CHANGELOG history.
Three tagged scripts live under `sql/mysql/`. `Versions`, `SchemaManager` on `SqlExecutor`, and the `upgrade-repository` action in `Cli` are in place.
`/api/status` now reports the active version through `DatabaseProbe.activeVersion`.
The `0.1` baseline decision is recorded, and the data model spec, REST spec, `docs/devops.md`, and `CHANGELOG.md` are updated.

Checks I ran in the worktree:
- `gradlew check -x slowTest`: Checkstyle, Spotless, and unit tests pass, including `SchemaScriptTest` (9), `VersionsSqlTagCoverageTest` (10), `CliTest` (8), and `ServerEndToEndTest` (21), with 0 failures.
- `python scripts/devops.py check` stops at `README.md:41` (MD014, `PLAN.md` does not resolve in the worktree). The stop is a worktree artifact that this change did not introduce.
- `slowTest`: all 8 slow classes skipped here because no MariaDB or Docker is available, so I could not re-run them.

I read `SchemaManager`, the three scripts, and `MysqlUpgradeIntegrationTest` instead. The logic is coherent:
- Upgrade refuses a non-empty database that has no active version.
- Upgrade refuses a database newer than the codebase.
- An upgrade of an empty database is compared with setup by a full schema signature.
- The destructive test is gated by `HISCORES_TEST_DB_ALLOW_DROP`.

## Defects
None.

## Process Gaps
- Non-blocking: The claim "107 of 108 slow tests pass" rests on the implementer's own run against a portable MariaDB. I could not reproduce it, because the slow suites skip without a database.
- Non-blocking: The task touched the undeclared `admin/tests/e2e/support.js` and the changed `DatabaseProbe.java` and `JdbcDatabaseProbe.java`; neither is in the Declared Files. The Execution Log mentions only `support.js`.
- Non-blocking: `README.md` links to `PLAN.md`, which does not exist in a worktree checkout, so `devops check` cannot pass there. This predates the task.

## Required Rework
None.
