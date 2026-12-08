---
id: T0016
owner: "@claude"
session: claude-20261208-0bfacf
needs: []
branch: task/T0016-implement-the-sign-in-routes-api-auth-token
worktree: .plan/work/T0016-implement-the-sign-in-routes-api-auth-token
status: completed
started_at: "2026-12-08T12:08:27Z"
ended_at: "2026-12-08T12:18:44Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 528.5, input: 116, output: 51905, cache_read: 8009776, cache_write: 174907}
  review: {turns: 1, duration_s: 67.3, input: 32, output: 5511, cache_read: 775198, cache_write: 52441}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T12:17:30Z"
reviewed_by: "@claude"
review_session: claude-20261208-37417a
work_duration: 616.2
completion-commit: fc871a9acafb47f46e81805878c393ff5432dca9
---
# T0016: Implement the sign-in routes /api/auth-token callback, POST, and DELETE with auth-client-java

## Goals
Add `auth-client-java` as a dependency, pinned to the version `todos.server` uses, and implement `GET /api/auth-token/callback`, `POST /api/auth-token`, and `DELETE /api/auth-token` as the REST specification defines them.
The first sign-in creates the user; each sign-in updates `name` and `email` and adds the `admin` realm when Auth reports it.
A one-time passcode works once and expires after 5 minutes; a session lasts 30 days and sets the `remember-me` cookie.
Keep request and response shapes identical to `todos.server`, as requirement `R12` requires.
Completion check: `python scripts/devops.py check`
Size estimate: 6 files, 400 lines

### Declared Files
- server/build.gradle
- gradle/libs.versions.toml
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/AuthTokenRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/AuthGateway.java
- server/src/test/java/com/pellicciotta/hiscores/server/AuthTokenRoutesTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Authentication and Sessions entries of docs/specs/rest-api-spec.md and the auth-client usage in the todos.server REST controller.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Implement]**
  Implemented sign-in routes, AuthGateway on auth-client-java 3.0.0, auth-* settings, and Authenticator wiring. Undeclared files touched: ApiHandler, ApiRequest, ServerConfig, ServerConfigTest, devops.md, rest-api-spec.md.

- [2026-12-08] **[Verify]**
  Check passes. Database-backed Store adapter untested: no Docker or MariaDB here, so slowTest skipped. Size note: 10 modified counted files, above the 8-file typical line, because config and docs changes were required.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 10.
  - Lines touched: 252.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read the REST spec sign-in entries and the todos.server controller; copied its Auth validation and realm lookup, and pinned auth-client-java 3.0.0.

- [2026-12-08] **[Verify]**
  Authored AuthTokenRoutesTest and end-to-end tests first; they failed to compile because AuthGateway and AuthTokenRoutes did not exist.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md, devops.md settings table, and the REST spec states and errors for the three routes.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets the goals.
  - Findings: [review-findings-1.md](T0016-implement-the-sign-in-routes-api-auth-token/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

