### Declared Files
- webapp/src/js/views/account.js
- webapp/src/js/views/settings.js
- webapp/src/js/views/dashboard.js
- webapp/tests/unit/account.test.js
- webapp/tests/e2e/account.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `account.test.js` covers time zone validation and the marked-for-deletion state helpers.
- Integration: `account.spec.js` edits the time zone, switches the theme, signs out, marks the account for deletion, and undoes it, with a mocked API at phone and desktop width.

Completion check: `python scripts/devops.py check`
