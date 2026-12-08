### Declared Files
- webapp/src/js/views/recycle-bin.js
- webapp/tests/unit/recycle-bin.test.js
- webapp/tests/e2e/recycle-bin.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

### Tests
- Unit: `recycle-bin.test.js` covers the purge-time wording and the does-not-place message.
- Integration: `recycle-bin.spec.js` restores, hits does-not-place, deletes for good, and empties the bin, with a mocked API.

Completion check: `python scripts/devops.py check`
