---
id: T0003
owner: "@claude"
needs: []
branch: task/T0003-implement-rest-controller-routes-for-auth-sso-users
worktree: .plan/work/T0003-implement-rest-controller-routes-for-auth-sso-users
status: active
started_at: "2026-12-08T11:02:26Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the Conventions and the Describe the API entry of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-11-24] **[Doc]**
  Companion task file scaffolded at task creation.
