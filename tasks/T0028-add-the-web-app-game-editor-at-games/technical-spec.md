### Declared Files
- webapp/src/js/views/game-editor.js
- webapp/src/js/views/my-games.js
- webapp/src/css/app.css
- webapp/tests/unit/game-editor.test.js
- webapp/tests/e2e/game-editor.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `game-editor.test.js` covers form validation and the `score-count` prune warning.
- Integration: `game-editor.spec.js` creates, edits, hits a stale revision and a duplicate name, and deletes a game, with a mocked API.

Completion check: `python scripts/devops.py check`
