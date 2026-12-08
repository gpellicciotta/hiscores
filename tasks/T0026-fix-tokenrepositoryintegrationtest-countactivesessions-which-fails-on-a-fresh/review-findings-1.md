---
task: T0026
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T16:04:26Z
reviewed_commit: "142efa2"
base_commit: "c39b78a"
branch: task/T0026-fix-tokenrepositoryintegrationtest-countactivesessions-which-fails-on-a-fresh
session: claude-20261208-dcc489
session_agent: claude-code
session_created_at: 2026-12-08T16:03:08Z
---
# Review Findings: Task T0026 (Round 1)

## Summary
The fix meets the goal. `countActiveSessionsCountsOnlySessionsThatHaveNotExpired` now reads `countActiveSessions()` before creating its sessions and asserts `before + 2`. This holds on a database that already holds sessions from other tests of the class. `countActiveSessions()` counts all non-expired `session` tokens globally, so the baseline approach is correct. The expired session, add-score token, and one-time code still stay out of the count. The diff is limited to that test and a CHANGELOG entry. `:server:compileTestJava` passes on my run.

## Defects
None

## Process Gaps
- Non-blocking: no MariaDB is available on this machine, so the fixed test was skipped and never ran against a database (`validation-proof.md` states this openly). Run `:server:slowTest --tests '*TokenRepositoryIntegrationTest'` against a database holding leftover sessions before relying on it.
- Non-blocking: the before/after delta assumes no other test class creates sessions concurrently on the same database. JUnit runs sequentially by default here, so this is fine today.

## Required Rework
None
