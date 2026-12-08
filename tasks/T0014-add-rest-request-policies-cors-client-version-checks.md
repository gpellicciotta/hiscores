---
id: T0014
owner: "@claude"
needs: []
branch: task/T0014-add-rest-request-policies-cors-client-version-checks
worktree: .plan/work/T0014-add-rest-request-policies-cors-client-version-checks
status: active
started_at: "2026-12-08T11:47:22Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the CORS, Client version, and Errors every route can give conventions of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
