---
id: T0029
owner: "@claude"
needs: []
branch: task/T0029-add-the-web-app-sharing-token-manager-at
worktree: .plan/work/T0029-add-the-web-app-sharing-token-manager-at
status: active
started_at: "2026-12-08T21:35:01Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0029: Add the web app sharing token manager at #/games/{game-id}/tokens

## Goals
Implement the Sharing token manager screen (anchor `token-manager`): list the add-score tokens of a game, create one with an optional expiry, revoke one, and revoke all in a Danger zone.
Each token shows its sharing link `#/games/{game-id}?token={token}` with a Copy button that moves the focus back and confirms in a toast.
Only the owner opens it; link it from the game editor and My games.
Compare with the token views of auth and todos.webapp and deviate only where it makes sense.
Completion check: `python scripts/devops.py check`
Size estimate: 5 files, 360 lines

### Declared Files
- webapp/src/js/views/token-manager.js
- webapp/src/js/views/my-games.js
- webapp/tests/unit/token-manager.test.js
- webapp/tests/e2e/token-manager.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read the token manager screen of the wireframes and the Add-Score Tokens entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
