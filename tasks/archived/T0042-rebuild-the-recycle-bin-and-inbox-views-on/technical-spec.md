### Declared Files
- webapp/src/js/views/recycle-bin.js
- webapp/src/js/views/inbox.js
- webapp/src/js/api.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/e2e/recycle-bin.spec.js
- webapp/tests/e2e/inbox.spec.js
- CHANGELOG.md

### Baseline
Todos sources are under `../todos.webapp/src/`. See `js/views/recycle-bin.js`, `js/ui/inbox.js`, and `css/views.css`.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: unit tests cover find, selection, and the days-left text.
- Integration: the two specs restore and delete several entries at once and discard notifications.

Completion check: `python scripts/devops.py check`
