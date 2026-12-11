### Declared Files
- webapp/src/js/views/account.js
- webapp/src/js/views/help.js
- webapp/src/js/main.js
- webapp/src/js/shell.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/e2e/account.spec.js
- webapp/tests/e2e/help.spec.js
- CHANGELOG.md

### Baseline
Todos sources are under `../todos.webapp/src/`. See `js/views/settings.js`, `js/views/help.js`.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: unit tests cover the Save-enabled rule and the visitor card set.
- Integration: `account.spec.js` and `help.spec.js` open both views as a visitor and close them with Escape.

Completion check: `python scripts/devops.py check`
