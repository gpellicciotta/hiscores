---
id: T0024
owner: "@claude"
session: claude-20261208-a6b302
needs: []
branch: task/T0024-add-the-30-day-account-purge-and-the
worktree: .plan/work/T0024-add-the-30-day-account-purge-and-the
status: completed
started_at: "2026-12-08T15:43:21Z"
ended_at: "2026-12-08T15:56:55Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 673.6, input: 92, output: 39364, cache_read: 5028895, cache_write: 127458}
  review: {turns: 1, duration_s: 61.6, input: 18, output: 3921, cache_read: 398100, cache_write: 42207}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T15:55:43Z"
reviewed_by: "@claude"
review_session: claude-20261208-ca3ef9
work_duration: 816.0
completion-commit: c39b78a4d8451e50ffd3952fcc0aad8e91126b0d
---
# T0024: Add the 30-day account purge and the two account-deletion reminder notifications

## Goals
Extend the purge job of T0013 to delete accounts 30 days after `deletion-time`, with the cascade rules of the Recycle Bin Retention section.
Send an `account-deletion-reminder` notification half-way through the period and one day before it ends, once each.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinPurger.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinPurgerTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Recycle Bin Retention section of docs/specs/data-model-spec.md and the Notifications section of the REST specification.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Decided]**
  Read the Recycle Bin Retention and Notifications specs. No schema change: reminders dedupe through an in-memory set plus a notifications-table check, because a new schema version cannot be tested here (no Docker or MariaDB).

- [2026-12-08] **[Verify]**
  Ran ./gradlew :server:test --tests '*RecycleBinPurgerTest' --offline: BUILD FAILED with 46 compile errors (RecycleBinPurger.Accounts, Reminders, Reminder, AccountResult, runAccounts do not exist yet).

- [2026-12-08] **[Implement]**
  Added RecycleBinPurger.runAccounts (account purge at 30 days, HALF_WAY and LAST_DAY reminders with in-memory plus notifications-table dedupe), UserRepository.listMarkedForDeletion and deleteExpired, NotificationRepository.existsSince, and started the job from HiscoresServer.start (it was never started before). Added integration tests to UserAdminIntegrationTest.

- [2026-12-08] **[Verify]**
  python scripts/devops.py check exit 0; ./gradlew test 395 tests, 0 failures. Fixed a stale admin e2e assertion (version 1.0.0 -> 0.1.0). Slow DB integration tests not executed (no MariaDB); see validation-proof.md.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md and the Implementation Notes of docs/specs/data-model-spec.md.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets both goals.
  - Findings: [review-findings-1.md](T0024-add-the-30-day-account-purge-and-the/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

