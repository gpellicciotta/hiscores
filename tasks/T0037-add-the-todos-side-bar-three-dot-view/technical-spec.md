### Declared Files
- webapp/src/index.html
- webapp/src/js/shell.js
- webapp/src/js/main.js
- webapp/src/js/view-actions.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/unit/shell.test.js
- webapp/tests/e2e/shell.spec.js
- CHANGELOG.md

### Baseline
Todos sources are under `../todos.webapp/src/`. See `js/ui/layout.js`, `js/ui/view-actions.js`, `js/ui/user-menu.js`, `css/app-chrome.css`, and the shared `app-nav.js`.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: unit tests cover the side bar state cycle and the view menu slot filling and emptying.
- Integration: `shell.spec.js` toggles the side bar, reloads, and opens Help and Settings as a visitor.

Completion check: `python scripts/devops.py check`
