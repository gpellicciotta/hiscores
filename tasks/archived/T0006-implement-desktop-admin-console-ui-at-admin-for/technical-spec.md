## Technical Specifications

Source of truth: `docs/specs/admin-spec.md` and `docs/specs/rest-api-spec.md`.
The screens reuse the vendored support.webapp admin modules and add a custom Games screen.

### Decisions
- **[Decided]** Overview, Users, Tokens, Logs, and Changelog mount the vendored `createAdmin*Screen` factories behind thin adapters (`admin/js/adapters.js`).
  Rejected: hand-built tables, which would duplicate tested design-system behavior.
- **[Decided]** Logs fetch the whole buffer (`GET /api/logs`, at most 1000 entries) and filter by text and exact level in the browser.
  The vendored Logs screen has no server-filter hook, so `level` and `q` are not sent; `admin-spec.md` is updated.
- **[Decided]** Games is custom (`admin/js/games.js`), since the design system has no Games screen.
- **[Decided]** `webapp/src/js/api.js` gains `listLogs`, `listTokens`, and `revokeToken`, one method per route.

### Declared Files
- admin/js/adapters.js
- admin/js/games.js
- admin/js/screens.js
- admin/js/main.js
- admin/tests/unit/adapters.test.js
- admin/tests/unit/games.test.js
- admin/tests/unit/screens.test.js
- admin/tests/e2e/console.spec.js
- admin/tests/e2e/screens.spec.js
- admin/tests/e2e/support.js
- webapp/src/js/api.js
- webapp/tests/unit/api.test.js
- docs/specs/admin-spec.md
- docs/design/ui-wireframes.html
- CHANGELOG.md

### Tests
- Unit: adapters map API answers to the shapes the vendored screens read (users paging, mark and undo bodies, add-score token naming, log time, 404 changelog).
- Unit: the games filter matches name, owner, and id; the API client has the three new routes.
- Integration: Playwright with a mocked `/api` walks all six screens as an admin, in light and dark.

Completion check: `python scripts/devops.py check`
