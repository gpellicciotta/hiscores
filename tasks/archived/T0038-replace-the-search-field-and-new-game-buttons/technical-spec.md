### Declared Files
- webapp/src/js/views/dashboard.js
- webapp/src/js/views/my-games.js
- webapp/src/js/views/add-bar.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/unit/add-bar.test.js
- webapp/tests/e2e/views.spec.js
- CHANGELOG.md

### Baseline
Todos sources are under `../todos.webapp/src/`. See `js/views/lists.js` (`createBar` and its key handling) and `js/views/add-bar.js`.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: unit tests cover filtering, the disabled reasons, Enter, and Escape.
- Integration: `views.spec.js` searches, adds a game by name, and lands in its editor; a visitor sees search only.

Completion check: `python scripts/devops.py check`
