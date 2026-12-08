---
id: T0003
owner: "@claude"
session: claude-20261208-fedbd1
needs: []
branch: task/T0003-implement-rest-controller-routes-for-auth-sso-users
worktree: .plan/work/T0003-implement-rest-controller-routes-for-auth-sso-users
status: completed
started_at: "2026-12-08T11:02:26Z"
ended_at: "2026-12-08T11:11:17Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 454.4, input: 82, output: 34908, cache_read: 3773660, cache_write: 105527}
  review: {turns: 1, duration_s: 54.1, input: 22, output: 3976, cache_read: 507121, cache_write: 41909}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T11:10:12Z"
reviewed_by: "@claude"
review_session: claude-20261208-e45022
work_duration: 529.2
completion-commit: c1a6b06b9f256fe92931ab008a2d4888d62314ea
---
# T0003: Add the REST routing core: router, JSON error bodies with codes, and the GET /api route index.

## Goals
Add an `ApiRouter` that matches a method and a path pattern with `{{placeholder}}` segments, and lets later tasks register routes with their realms and a one-sentence description.
Add `ApiException` and one error writer that sends `{"status": "error", "code": ..., "message": ..., "details": ...}` as the Conventions of the REST specification require.
Add request helpers for query parameters, JSON bodies (`400 invalid-body`), and integer identifiers (`400 invalid-identifier`).
Serve `GET /api` from the registered routes, sorted by `uri-pattern`, and move `GET /api/version` onto the router.
Answer an unknown path with a JSON 404 and a wrong method with a JSON 405, so the web app fallback never answers `/api`.
Completion check: `python scripts/devops.py check`
Size estimate: 8 files, 450 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ApiHandler.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiRouter.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiException.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiRequest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ApiRouterTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ApiRequestTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Conventions and the Describe the API entry of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-11-24] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  New tests fail: compilation reports 35 errors for missing ApiRouter, ApiRequest, ApiException.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md and marked GET /api served in the REST spec; added 404, 405, and 500 error codes.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 9.
  - Lines touched: 933.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read the REST spec Conventions and the Describe the API entry.

- [2026-12-08] **[Implement]**
  Authored ApiRouterTest, ApiRequestTest, and end-to-end tests before any production code.

- [2026-12-08] **[Implement]**
  Implemented ApiRouter, ApiRequest, ApiException, and moved ApiHandler routes onto the router.

- [2026-12-08] **[Implement]**
  Size note: new files count 933 lines; one cohesive routing subsystem, so not split.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets every goal of T0003 and I approve it.
  - Findings: [review-findings-1.md](T0003-implement-rest-controller-routes-for-auth-sso-users/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

