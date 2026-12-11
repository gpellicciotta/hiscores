---
task: T0041
round: 1
verdict: rejected
blocking: 1
reviewer: "@codex"
reviewed_at: 2026-12-11T17:20:21Z
reviewed_commit: "bae2c94"
base_commit: "de865a6"
branch: task/T0041-turn-the-account-view-into-a-todos-style
session: codex-20261211-dd876e
session_agent: codex
session_created_at: 2026-12-11T17:16:29Z
---
# Review Findings: Task T0041 (Round 1)

## Summary

The project check passed, but signed-in Settings does not meet the approved card order.

## Defects

- **Blocking:** `webapp/src/js/views/account.js` renders the Account card before Danger zone for active users.
  The task goal and `docs/design/ui-review-2026-12-09.md` require the account card last.
  Consequently, signed-in users see Danger zone after Account.

## Process Gaps

None.

## Required Rework

- Place the Account card last for signed-in users and verify the order with an affected browser test.
