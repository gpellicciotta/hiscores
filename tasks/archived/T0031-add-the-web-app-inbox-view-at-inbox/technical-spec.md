### Declared Files
- webapp/src/js/views/inbox.js
- webapp/src/js/notifications.js
- webapp/tests/unit/notifications.test.js
- webapp/tests/e2e/inbox.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `notifications.test.js` covers the unread count and the time wording.
- Integration: `inbox.spec.js` reads, follows, discards, and clears notifications, with a mocked API.

Completion check: `python scripts/devops.py check`
