### Declared Files
- webapp/src/js/shell.js
- webapp/src/js/main.js
- webapp/src/js/views/dashboard.js
- webapp/src/css/app.css
- webapp/tests/unit/shell.test.js
- webapp/tests/e2e/shell.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `shell.test.js` builds the menu and sidebar entries for a user, an admin, and a signed-out visitor.
- Integration: `shell.spec.js` shows the bell badge, opens the menu, shows Admin Console in the menu and the sidebar only for an admin, keeps the account button at the right edge at 1920 px width, and reaches Account, Bin, and Help.

Completion check: `python scripts/devops.py check`
