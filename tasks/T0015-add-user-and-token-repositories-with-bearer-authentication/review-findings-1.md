---
task: T0015
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T12:08:05Z
reviewed_commit: "e8b9747"
base_commit: "8bcf99f"
branch: task/T0015-add-user-and-token-repositories-with-bearer-authentication
session: claude-20261208-c83d75
session_agent: claude-code
session_created_at: 2026-12-08T12:07:07Z
---
# Review Findings: Task T0015 (Round 1)

## Summary
The work meets the goals. `UserRepository`, `TokenRepository`, `Caller`, and `Authenticator` exist, and the unique `tokens.secret` column is in `schema.sql` and `data-model-spec.md` with a `[Decided]` note.
- **Authenticator:** it reads `Authorization: Bearer` and `X-Add-Score-Token`. A missing credential gives a public caller. An unknown, expired, or wrong-type credential gives `401`. The `require*` methods return `401` without credentials and `403` without the role.
- **`me`:** `ApiRequest.userId` resolves `me` to the caller, or `401` without a session.
- **Expired tokens:** `findActiveBySecret` and the list and find methods skip them in SQL. `Authenticator` also checks expiry against its clock.
- **Docs:** CHANGELOG, data-model-spec, and rest-api-spec are updated.

Verification I ran:
- `./gradlew check`: BUILD SUCCESSFUL.
- `:server:test --rerun-tasks`: `AuthenticatorTest` (29), `ApiRouterTest` (13), and `SchemaScriptTest` (9) pass with 0 failures.
- `UserRepositoryIntegrationTest` (10) and `TokenRepositoryIntegrationTest` (17) were skipped, as no MariaDB is available (`HISCORES_TEST_DB_JDBC_URL` is unset, no docker or mariadb binary here). I could not confirm the repository SQL against a real database.
- `python scripts/devops.py check` fails only at `lint-markdown`: `README.md:41` has the relative link `PLAN.md`, which does not exist in the worktree. This is unrelated to the diff, and the Execution Log states it.

I read the repository SQL and found no defect. It uses `JSON_VALUE` for the game filter as `HiscoreRepository` already does, deletes a one-time code in one statement, and has a case-sensitive unique `secret` through the `utf8mb4_bin` collation.

## Defects
None.

## Process Gaps
- Non-blocking: the repository integration tests (27 cases) did not execute in this environment, so the SQL has only compile-level evidence. Run them once against MariaDB (`python scripts/devops.py server start` plus `HISCORES_TEST_DB_JDBC_URL`) before relying on them.
- Non-blocking: `ApiHandler` still builds `new ApiRouter()` without an `Authenticator`. The task does not require wiring, but no production route authenticates until a later task does this.
- Non-blocking: the diff touches files outside Declared Files: `ApiRequest.java`, `SchemaScriptTest.java`, `CHANGELOG.md`, and `rest-api-spec.md`. The log discloses `ApiRequest`. The size estimate was 8 files, 480 lines, and the actual change was 15 files and 1,924 lines.
- Non-blocking: the completion check `python scripts/devops.py check` fails in this worktree on the README `PLAN.md` link, a worktree artifact that is not caused by this change.

## Required Rework
None.
