---
id: T0029
owner: "@claude"
session: claude-20261208-f3e7d8
needs: []
branch: task/T0029-add-the-web-app-sharing-token-manager-at
worktree: .plan/work/T0029-add-the-web-app-sharing-token-manager-at
status: completed
started_at: "2026-12-08T21:35:01Z"
ended_at: "2026-12-08T22:04:14Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 981.1, input: 116, output: 35581, cache_read: 6521175, cache_write: 141969}
  review: {turns: 2, duration_s: 722.8, input: 269452, output: 35944, cache_read: 4512305}
review_status: approved
review_round: 2
review_requested_at: "2026-12-08T21:57:45Z"
review_session: antigravity-20261208-ad6f22
work_duration: 1751.7
reviewed_by: "@gemini"
completion-commit: 23689d607bac358950d6b2dc72697de95bfd7598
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
- [x] **[Review]**    Obtain review approval of the finished work before completion.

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

- [2026-12-08] **[Review]**
  Round 1 rejected by @gemini: The sharing token manager implementation meets all functional goals, matches the REST API specification, and passes the full `devops.py check`.
  - Findings: [review-findings-1.md](T0029-add-the-web-app-sharing-token-manager-at/review-findings-1.md).

- [2026-12-08] **[Implement]**
  Rework: unit test now uses local now; e2e expiry assertion is timezone-neutral; documented token-link and token-meta in style guide and gallery.

- [2026-12-08] **[Verify]**
  Check passes; token tests pass under America/New_York and Pacific/Kiritimati.
  - Proof appended to validation-proof.md.

- [2026-12-08] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 2 approved by @gemini: Approved.
  - Findings: [review-findings-2.md](T0029-add-the-web-app-sharing-token-manager-at/review-findings-2.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

