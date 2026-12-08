---
id: T0016
owner: "@claude"
needs: []
branch: task/T0016-implement-the-sign-in-routes-api-auth-token
worktree: .plan/work/T0016-implement-the-sign-in-routes-api-auth-token
status: active
started_at: "2026-12-08T12:08:27Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the Authentication and Sessions entries of docs/specs/rest-api-spec.md and the auth-client usage in the todos.server REST controller.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
