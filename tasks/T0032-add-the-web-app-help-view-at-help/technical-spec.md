### Declared Files
- webapp/src/js/views/help.js
- webapp/tests/unit/help.test.js
- webapp/tests/e2e/help.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `help.test.js` groups changelog entries by category.
- Integration: `help.spec.js` shows the version and the releases, and works signed out, with a mocked API.

Completion check: `python scripts/devops.py check`
