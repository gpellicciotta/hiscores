---
task: T0022
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T14:26:19Z
reviewed_commit: "0ebd291"
base_commit: "684bdba"
branch: task/T0022-implement-the-notification-routes-under-api-notifications
session: claude-20261208-2ee589
session_agent: claude-code
session_created_at: 2026-12-08T14:25:24Z
---
# Review Findings: Task T0022 (Round 1)

## Summary
The four routes (list, mark as read, discard, clear-all) match the REST spec and the task goals.
Each route requires a Registered caller and uses the caller's own user id, so an unknown or foreign id answers `404 unknown-notification`.
Responses match the spec: `Notification` shape with `read` and `read-time`, `Result` bodies, and singular/plural wording for the clear-all count.
Tests were written first (16 route tests plus one running-server test) and cover the foreign/unknown 404, idempotent mark-as-read, a bad id, and authentication.
`./gradlew :server:test --rerun-tasks` passed: 347 tests, 0 failures, 0 skipped.
The spec table and CHANGELOG were updated, and the `ServerEndToEndTest` route list now includes the new routes.

## Defects
None

## Process Gaps
- `python scripts/devops.py check` fails in this worktree at markdown lint because `PLAN.md` is absent (`README.md:41` link). The log says a temporary `PLAN.md` was needed. This comes from the worktree layout, not the change.
- `ServerEndToEndTest.java`, the spec, and CHANGELOG.md are outside the declared files. The log records them as undeclared.
- I did not run the MariaDB integration tests, which skip without `HISCORES_TEST_DB_JDBC_URL`.

## Required Rework
None
