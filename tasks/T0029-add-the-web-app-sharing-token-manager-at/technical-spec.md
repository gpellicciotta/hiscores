### Declared Files
- webapp/src/js/views/token-manager.js
- webapp/src/js/views/my-games.js
- webapp/tests/unit/token-manager.test.js
- webapp/tests/e2e/token-manager.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `token-manager.test.js` builds the sharing link and the expiry request.
- Integration: `token-manager.spec.js` lists, creates, copies, revokes, and revokes all tokens, with a mocked API.

Completion check: `python scripts/devops.py check`
