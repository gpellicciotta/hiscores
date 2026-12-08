---
task: T0014
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T11:54:54Z
reviewed_commit: "907aa07"
base_commit: "32e156f"
branch: task/T0014-add-rest-request-policies-cors-client-version-checks
session: claude-20261208-ff86d1
session_agent: claude-code
session_created_at: 2026-12-08T11:54:04Z
---
# Review Findings: Task T0014 (Round 1)

## Summary
The work meets all four goals.
- CORS: the listed origin is echoed, `Vary: Origin` is set on every API answer, and the preflight answers a credential-free `204`.
- `426 upgrade-required` carries an `Upgrade` header and exempts `GET /api`, `/api/status`, `/api/version`, and `/api/changelog`.
- The per-IP throttle returns `429 too-many-requests` with `Retry-After`, defaulting to 120 requests a minute.
- The REST Conventions, `docs/devops.md`, and `CHANGELOG.md` document the settings and behavior.

Evidence from my own runs:
- `./gradlew :server:test --rerun-tasks` passed: 99 tests, `RequestPoliciesTest` 18 of 18, 0 failures.
- Webapp (69), admin (14), and script (27) tests pass.
- `devops lint` and `devops check` fail only on `README.md:41 MD014`, the `PLAN.md` link that does not resolve in a worktree. The Execution Log records this as environmental, and this change does not touch it.

## Defects
None.

## Process Gaps
- Non-blocking: the Goals and the REST Conventions name the settings `CORS_ALLOWED_ORIGINS` and `RATE_LIMIT_PER_MINUTE`. The implementation uses `--cors-allowed-origins` and `HISCORES_CORS_ALLOWED_ORIGINS`, matching the existing `HISCORES_` convention. The devops.md table documents the real names, but the Conventions bullets still use the bare names. Consider aligning the wording.
- Non-blocking: without `X-Forwarded-For`, every client shares one `unknown` address, so a direct deployment has a single global 120-per-minute budget. The Execution Log and both docs state this, and follow-up T0007 is filed in support.java, so it is a known limitation.
- Non-blocking: a client can spoof `X-Forwarded-For` to dodge the throttle when no trusted proxy sits in front. The devops note says the proxy sets the header, but it does not say the server must be reachable only through that proxy.
- Non-blocking: the Declared Files omit `HiscoresServer.java` and `docs/devops.md`. The log discloses both as touched.

## Required Rework
None.
