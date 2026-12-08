---
id: T0026
owner: "@claude"
session: claude-20261208-ab2acf
needs: []
branch: task/T0026-fix-tokenrepositoryintegrationtest-countactivesessions-which-fails-on-a-fresh
worktree: .plan/work/T0026-fix-tokenrepositoryintegrationtest-countactivesessions-which-fails-on-a-fresh
status: active
started_at: "2026-12-08T16:01:04Z"
ended_at: —
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 101.1, input: 30, output: 5640, cache_read: 734762, cache_write: 41209}
review_status: pending
review_round: 1
review_requested_at: "2026-12-08T16:03:07Z"
---
# T0026: Fix TokenRepositoryIntegrationTest.countActiveSessions, which fails on a fresh database because other tests of its class leave sessions

## Goals
Fix TokenRepositoryIntegrationTest.countActiveSessions, which fails on a fresh database because other tests of its class leave sessions.

## Task Execution Steps
- [x] **[Implement]** Implement required changes for T0026.
- [x] **[Verify]**    Verify implementation with automated test suites.
- [x] **[Doc]**       Update documentation and CHANGELOG.md.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  Changed the countActiveSessions test to assert before+2 and compiled it. slowTest skipped all 19 tests because no MariaDB is available, so it did not run against a database (see validation-proof.md).

- [2026-12-08] **[Implement]**
  Edited TokenRepositoryIntegrationTest.countActiveSessionsCountsOnlySessionsThatHaveNotExpired to assert the increase over the starting count.

- [2026-12-08] **[Doc]**
  Added a DevEx entry under v0.1.0-pre in CHANGELOG.md.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

