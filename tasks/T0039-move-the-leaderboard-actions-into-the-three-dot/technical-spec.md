### Declared Files
- webapp/src/js/views/leaderboard.js
- webapp/src/js/api.js
- webapp/src/css/app.css
- webapp/tests/e2e/views.spec.js
- CHANGELOG.md

### Baseline
Todos sources are under `../todos.webapp/src/`. See `js/ui/list-actions.js` and `js/views/list-editor.js` for the menu and Undo toast.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: unit tests cover who gets a delete button and which menu entries each role gets.
- Integration: `views.spec.js` deletes an own score, undoes it, and checks a visitor gets no delete button.

Completion check: `python scripts/devops.py check`
