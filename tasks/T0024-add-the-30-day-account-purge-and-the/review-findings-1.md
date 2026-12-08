---
task: T0024
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T15:56:52Z
reviewed_commit: "946bb3c"
base_commit: "1679057"
branch: task/T0024-add-the-30-day-account-purge-and-the
session: claude-20261208-ca3ef9
session_agent: claude-code
session_created_at: 2026-12-08T15:55:46Z
---
# Review Findings: Task T0024 (Round 1)

## Summary
The work meets both goals.
`RecycleBinPurger.runAccounts` deletes an account once its `deletion-time` is 30 days old.
It sends an `account-deletion-reminder` at day 15 and at day 29, once each.
`UserRepository.deleteExpired` rechecks the time under a row lock, so a restored account stays.
The cascade matches the Recycle Bin Retention section: the schema sets `scores.player-id` to `ON DELETE SET NULL` and cascades the games, tokens, and notifications of the user.
`HiscoresServer` now starts and closes the purger. Before this change nothing started the job.
I ran `./gradlew :server:test --offline`: it passed, and `RecycleBinPurgerTest` shows 19 tests with 0 failures.
The tests cover the purge day, both reminder days, no repeats, restart dedupe, undo and re-mark, per-account failure isolation, and a failed send retried.
I did not rerun the full `devops.py check`.
I rely on the recorded exit 0 in `validation-proof.md` and the passing server suite.

## Defects
None.

## Process Gaps
- Non-blocking: the diff touches files that the task does not declare: `HiscoresServer.java`, `NotificationRepository.java`, `UserAdminIntegrationTest.java`, `data-model-spec.md`, `CHANGELOG.md`, and `admin/tests/e2e/screens.spec.js`. Starting the job and adding `existsSince` need the first two. The e2e version assertion fix (1.0.0 to 0.1.0) is unrelated to this task, although the Execution Log mentions it.
- Non-blocking: the integration scenario "a purged account leaves its scores with a null `player-id`" is only written, not run. The two slow tests in `UserAdminIntegrationTest` need MariaDB, which was unavailable, and `validation-proof.md` says so openly. The schema FK (`ON DELETE SET NULL`) supports the expected behavior. Run those tests once a database is available.
- Non-blocking: the Execution Log notes a "temporary copy of PLAN.md" used for the check. That is outside the task scope and has been removed.
- Non-blocking: reminder dedupe relies on an in-memory set plus a notifications-table lookup, not a schema column. A user who discards a reminder and then waits for a server restart can get it again. The spec documents this trade-off.

## Required Rework
None.
