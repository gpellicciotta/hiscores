---
task: T0023
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T14:56:39Z
reviewed_commit: "89c9d8d"
base_commit: "0f27053"
branch: task/T0023-implement-the-operations-routes-full-status-changelog-shutdown
session: claude-20261208-23ca18
session_agent: claude-code
session_created_at: 2026-12-08T14:55:15Z
---
# Review Findings: Task T0023 (Round 1)

## Summary
The work meets every goal, and I found no blocking defect.
- `GET /api/status` has the documented shape. `logged-in-session-count` shows for admins only and is `null` when the database fails. The route stays reachable while the server stops.
- `GET /api/changelog` parses `CHANGELOG.md` into releases with status, date, and categorized entries. It answers `404 no-changelog` when the file is missing.
- `DELETE /api/server` needs an Admin session and a start-up `X-Shutdown-Token`, which it compares in constant time. It answers `202`, stops after 500 ms, and every other route answers `503 server-stopping` meanwhile.
- `GET /api/logs` reads a fixed 1000-entry `LogBuffer` with `level`, `q`, and paging. Stable ids keep paging bookmarks valid, and an invalid `level` gives `400`.
- The buffer redacts registered secrets, including the shutdown token, and `Bearer` values before it stores an entry. The code logs no other secrets.
- CHANGELOG.md, rest-api-spec.md, and devops.md match the behavior.

Verification I ran in the worktree:
- `./gradlew build`: `BUILD SUCCESSFUL`. Checkstyle, spotless, and javadoc are included.
- `./gradlew :server:test --rerun-tasks`: `BUILD SUCCESSFUL`, with no failures. The new `ChangelogParserTest`, `LogBufferTest`, and `ServerEndToEndTest` cases are included.
- `python scripts/devops.py check`: fails only at `README.md:41` (MD014, `PLAN.md` does not resolve). The worktree has no `PLAN.md`, and the change does not touch that link.

## Defects
None.

## Process Gaps
- Non-blocking: the author did not capture a failing-test run before implementing. The Execution Log and validation-proof.md admit this, but the TDD step is unmet.
- Non-blocking: the slow MariaDB test `TokenRepositoryIntegrationTest.countActiveSessionsCountsOnlySessionsThatHaveNotExpired` and the SQL of `TokenRepository.countActiveSessions` did not run, because there is no Docker. The SQL is a simple `COUNT(*)`, and the unit and end-to-end tests use a stubbed count. Run the slow suite where Docker exists.
- Non-blocking: `python scripts/devops.py check` does not complete in the worktree, because of the missing `PLAN.md` and the missing `node_modules`. Both come from the environment, not the change.
- Non-blocking style: `Info.buildTime`, `ChangelogParser.toJson`, and `ApiHandler` use inline fully-qualified names such as `java.nio.file.Files` and `com.google.gson.JsonPrimitive` instead of imports.

## Required Rework
None.
