---
id: T0014
owner: "@claude"
session: claude-20261208-af7396
needs: []
branch: task/T0014-add-rest-request-policies-cors-client-version-checks
worktree: .plan/work/T0014-add-rest-request-policies-cors-client-version-checks
status: completed
started_at: "2026-12-08T11:47:22Z"
ended_at: "2026-12-08T11:54:57Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 387.3, input: 84, output: 33637, cache_read: 3906991, cache_write: 108720}
  review: {turns: 1, duration_s: 47.0, input: 18, output: 3297, cache_read: 386007, cache_write: 38128}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T11:54:02Z"
reviewed_by: "@claude"
review_session: claude-20261208-ff86d1
work_duration: 453.8
completion-commit: 8bcf99f1213d76cb581c967b848b1ad3a1111771
---
# T0014: Add REST request policies: CORS, Client-Version checks with 426, and the per-IP throttle with 429

## Goals
Add CORS as the Conventions define: allowed origins from `CORS_ALLOWED_ORIGINS`, the echoed origin with `Vary: Origin`, the listed methods and headers, and a credential-free `204` preflight.
Reject a client below its `min-client-versions` entry with `426 upgrade-required` and an `Upgrade` header, except on `GET /api`, `/api/status`, `/api/version`, and `/api/changelog`.
Throttle requests per client IP with `429 too-many-requests`; default 120 requests a minute, set by `RATE_LIMIT_PER_MINUTE`.
Document the throttle limit and the new settings in the Conventions of the REST specification and in docs/devops.md.
Completion check: `python scripts/devops.py check`
Size estimate: 7 files, 420 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ServerConfig.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiHandler.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerConfigTest.java
- server/src/main/java/com/pellicciotta/hiscores/server/CorsPolicy.java
- server/src/main/java/com/pellicciotta/hiscores/server/ClientVersionPolicy.java
- server/src/main/java/com/pellicciotta/hiscores/server/RequestThrottle.java
- server/src/test/java/com/pellicciotta/hiscores/server/RequestPoliciesTest.java
- docs/specs/rest-api-spec.md

## Task Execution Steps
- [x] **[Read]**      Read the CORS, Client version, and Errors every route can give conventions of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  New tests fail to compile against missing policy classes and config accessors.

- [2026-12-08] **[Implement]**
  Added CorsPolicy, ClientVersionPolicy, RequestThrottle, three settings, and ApiHandler wiring. Undeclared files touched: HiscoresServer.java, docs/devops.md.

- [2026-12-08] **[Decided]**
  Client address is the first X-Forwarded-For entry because support.http Request has no socket address; follow-up T0007 filed in support.java.

- [2026-12-08] **[Verify]**
  Full devops check passed; README PLAN.md link needs a PLAN.md copy in worktrees.
  - RequestPoliciesTest: 18 passed.
  - Files touched: 6.
  - Lines touched: 213.
  - Reopenings: 0.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md, the REST Conventions (throttle, Upgrade, Retry-After), and the devops.md settings table.

- [2026-12-08] **[Read]**
  Read the CORS, Client version, and Errors conventions; the spec lacked throttle details, now added.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets all four goals.
  - Findings: [review-findings-1.md](T0014-add-rest-request-policies-cors-client-version-checks/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

