---
task: T0442
round: 2
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-12T14:47:38Z
reviewed_commit: "0d9d8bb"
base_commit: "6bad489"
branch: task/T0442-add-an-invented-review-dataset-and-a-devops
session: claude-20261212-7ea8e9
session_agent: claude-code
session_created_at: 2026-12-12T14:40:50Z
---
# Review Findings: Task T0442 (Round 2)

## Summary
**[Decided]** Approve: commit `0d9d8bb` resolves the round 1 blocking defect, and the rework introduces no blocking defects.

- `GET /__review/session` now returns only `start-id`.
  `POST` opens a new 30-day session for the seed user, and the server never hands out the seed token.
- Sign out revokes only that browser's session, so a fresh browser still signs in.
  The signed-out browser stays signed out because its stored `start-id` matches.
- `WebAppHandlerTest` drives the real `DELETE /api/auth-token` through `HiscoresServer`.
  The e2e spec clicks the real Sign out button and then opens a fresh browser context.

Verification run by this reviewer:
- `python scripts/devops.py check` exited 0.
  It reported Vitest 222/222 and 38/38, pytest 108 passed, and Playwright passes; the build succeeded.
- `gradlew :server:test --rerun --tests *WebAppHandlerTest --tests *AuthTokenRoutesTest` exited 0.
  WebAppHandlerTest passed 9/9 and AuthTokenRoutesTest passed 21/21.
- With Docker unavailable, `review-harness.py` ran against the throwaway portable MariaDB on port 33062.
  On a freshly started instance, `HISCORES_REVIEW_URL=http://localhost:8090 npx playwright test tests/e2e/review-instance.spec.js --project desktop-light` passed 6/6.
  That includes `signing out keeps this browser signed out and lets a fresh browser sign in`.
  All spawned processes were stopped afterwards.

## Defects
None.

## Process Gaps
- **Non-blocking:** `docs/devops.md:84` still describes `--review-session-token` as the "Session that a review instance hands to its web app".
  The server now uses it only as a seed and never hands it out.
- **Non-blocking:** The `POST /__review/session` response example in `docs/specs/rest-api-spec.md` uses `{{review-session-token}}`.
  That suggests it returns the configured token, though it returns a new one.
  The `405` answer for other methods is also undocumented.
- **Non-blocking:** The Execution Log records the red phase for the rework's Vitest tests only.
  It has no failing-first evidence for the new `WebAppHandlerTest` cases.
- **Non-blocking:** Rerunning `review-instance.spec.js` back to back against one instance hits the server's `429` rate limiter.
  That makes the spec fail as a false positive, so it needs a fresh `review start` for each run.
  The spec header could note this.
- **Non-blocking:** Docker remains unavailable, so the real `docker exec` path of `devops.py review start` is still unverified end to end.

## Required Rework
None.
