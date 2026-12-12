---
task: T0442
round: 1
verdict: rejected
blocking: 1
reviewer: "@codex"
reviewed_at: 2026-12-12T12:32:50Z
reviewed_commit: "61c5e2e"
base_commit: "6bad489"
branch: task/T0442-add-an-invented-review-dataset-and-a-devops
session: codex-20261212-44aa62
session_agent: codex
session_created_at: 2026-12-12T12:31:47Z
---
# Review Findings: Task T0442 (Round 1)

## Summary
**[Decided]** Reject: signing out revokes the shared review token, preventing subsequent reviewers from signing in until restart.

Affected pytest, Vitest, and JUnit suites passed. Docker was unavailable, so the actual container integration remains unverified.

## Defects
- **Blocking:** `webapp/src/js/main.js:205` calls `api.signOut()`, and `AuthTokenRoutes.java:349` revokes the token.
  The review endpoint continues returning that same revoked token for the entire server start.
  A fresh browser or cleared storage therefore cannot load `/api/users/me` or sign in after anyone signs out.
  This defeats the review instance's automatic sign-in until the server restarts.
  The end-to-end test at `webapp/tests/e2e/review-instance.spec.js:130` removes local storage directly instead of exercising Sign out, hiding this behavior.

## Process Gaps
- **Non-blocking:** Docker was unavailable. The documented integration run substituted a portable MariaDB harness for Docker.

## Required Rework
- Preserve a usable review sign-in for subsequent browser sessions after an actual Sign out, while keeping the signing-out browser signed out until restart.
- Exercise the real Sign out control and a fresh browser session in the integration test.
- Rerun the affected tests and record the results.