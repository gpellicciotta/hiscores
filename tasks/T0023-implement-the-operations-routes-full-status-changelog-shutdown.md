---
id: T0023
owner: "@claude"
needs: []
branch: task/T0023-implement-the-operations-routes-full-status-changelog-shutdown
worktree: .plan/work/T0023-implement-the-operations-routes-full-status-changelog-shutdown
status: active
started_at: "2026-12-08T14:44:02Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0023: Implement the operations routes: full status, changelog, shutdown, and in-memory log entries

## Goals
Complete `GET /api/status` to the documented shape, and add `GET /api/changelog` built from `CHANGELOG.md`.
Add `DELETE /api/server` with the start-up shutdown token, and `GET /api/logs` over a fixed-size in-memory log buffer with `level`, `q`, and paging.
Never write a secret to the log buffer.
Completion check: `python scripts/devops.py check`
Size estimate: 7 files, 450 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ApiHandler.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/StatusRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/ChangelogParser.java
- server/src/main/java/com/pellicciotta/hiscores/server/LogBuffer.java
- server/src/test/java/com/pellicciotta/hiscores/server/ChangelogParserTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/LogBufferTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java

## Task Execution Steps
- [ ] **[Read]**      Read the Operations and Diagnostics entries of docs/specs/rest-api-spec.md and the changelog rules of the rest-api-guidelines skill.
- [ ] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the routes and classes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [ ] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
