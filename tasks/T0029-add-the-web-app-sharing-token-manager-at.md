---
id: T0029
owner: "@claude"
session: claude-20261208-f3e7d8
needs: []
branch: task/T0029-add-the-web-app-sharing-token-manager-at
worktree: .plan/work/T0029-add-the-web-app-sharing-token-manager-at
status: active
started_at: "2026-12-08T21:35:01Z"
ended_at: —
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 797.4, input: 96, output: 31601, cache_read: 5132453, cache_write: 128139}
review_status: pending
review_round: 1
review_requested_at: "2026-12-08T21:48:30Z"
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
- [x] **[Read]**      Read the token manager screen of the wireframes and the Add-Score Tokens entries of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the view and its routes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [x] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  New unit and Playwright tests fail before implementation: module missing, all 19 e2e tests red.

- [2026-12-08] **[Implement]**
  Added token-manager view and routes; moved ask() to common.js, linked from game editor, with token-link CSS.
  - Undeclared files touched: common.js, game-editor.js, app.css.

- [2026-12-08] **[Verify]**
  devops.py check passed; screens match wireframe at phone and desktop width.
  - Proof in validation-proof.md.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 10.
  - Lines touched: 665.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read wireframe states and Add-Score Token routes; decided an always-visible create form with expiry field replaces the Create token header button.

- [2026-12-08] **[Doc]**
  Added changelog bullet and bumped service worker VERSION to 7 with token-manager.js precached. Correction: lines touched were 659.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

