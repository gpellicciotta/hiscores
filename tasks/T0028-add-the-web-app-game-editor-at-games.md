---
id: T0028
owner: "@claude"
needs: []
branch: task/T0028-add-the-web-app-game-editor-at-games
worktree: .plan/work/T0028-add-the-web-app-game-editor-at-games
status: active
started_at: "2026-12-08T20:59:06Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0028: Add the web app game editor at #/games/new and #/games/{game-id}/edit, with a New game button

## Goals
Implement the Game editor screen (anchor `game-editor`): create with `POST /api/games`, edit with `PUT /api/games/{game-id}` and `If-Match`, and show `412 stale-revision` and `409 duplicate-game-name` on the field.
Add a New game button to My games that is a round floating button at the bottom right on phones, and an Edit link per game.
Put Delete game in a Danger zone card that moves the game to the recycle bin with a confirmation.
Lower `score-count` asks for confirmation, since it prunes scores. Compare with the editors of todos.webapp and deviate only where it makes sense.
Completion check: `python scripts/devops.py check`
Size estimate: 6 files, 420 lines

### Declared Files
- webapp/src/js/views/game-editor.js
- webapp/src/js/views/my-games.js
- webapp/src/css/app.css
- webapp/tests/unit/game-editor.test.js
- webapp/tests/e2e/game-editor.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read the game editor screen of the wireframes and the Games entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
