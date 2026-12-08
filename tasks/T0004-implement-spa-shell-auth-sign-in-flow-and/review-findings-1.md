---
task: T0004
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T11:27:20Z
reviewed_commit: "ff41165"
base_commit: "c1a6b06"
branch: task/T0004-implement-spa-shell-auth-sign-in-flow-and
session: claude-20261208-074034
session_agent: claude-code
session_created_at: 2026-12-08T11:25:33Z
---
# Review Findings: Task T0004 (Round 1)

## Summary
Approved. The commit delivers all three goals: a SPA shell with a hash router, the Auth sign-in flow, and a REST API client in the webapp.

Checks I ran in the worktree:
- `npx vitest run`: 68 passed.
- `npx eslint .`: clean.
- `npm run -s check:design`: integrity and conformance PASS.
- `npx playwright test`: 40 passed across the four projects (desktop and mobile, light and dark).

Sign-in matches `docs/specs/rest-api-spec.md`:
- `GET /api/auth-token/callback` returns the one-time passcode, `POST /api/auth-token` takes Basic email:passcode, and `GET /api/users/me` loads the user.
- The `state` check rejects login CSRF and a return that no sign-in started.
- The authorization code is stripped from the address and history.
- The session lives in `localStorage` with an expiry check.
- A `401` on a request that carried the session token shows a session-expired banner.
- Sign-out revokes the token on the server.

The API client has one method per spec route, `Client-Version`, `If-Match`, and sharing-token handling. `ApiError` carries the server's error code. The service worker now leaves `/api/` to the page. CHANGELOG, `devops.md`, and the style guide are updated. The task file records red-phase and green-phase evidence and before/after screenshots.

## Defects
None.

## Process Gaps
- `python scripts/devops.py check` fails only because `README.md` links `PLAN.md`, which the worktree does not hold. The task file and proof disclose this; it is unrelated to the change. I did not re-run it.
- Non-blocking: the REST spec still marks the auth routes as `planned`. This is correct, because the server side is not part of this task.

## Required Rework
None.
