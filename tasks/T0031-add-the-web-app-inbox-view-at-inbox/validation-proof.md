## Walkthrough & Validation

The Inbox view builds on the vendored `attachInbox` pattern. `notifications.js` holds the unread count, time wording, and `action-url` helpers.
Screenshots of the finished view: [desktop](inbox-desktop-light.png) and [phone](inbox-mobile-light.png). Both match the wireframe, plus a per-card Discard and the Danger zone the task goals require.

### Failing tests before the implementation (TDD)

Command: `npx vitest run tests/unit/notifications.test.js` in `webapp/`, exit 1.
Command: `npx playwright test tests/e2e/inbox.spec.js --project=desktop-light`, exit 1, every test failed (the `#/inbox` route did not exist).

```text
Test Files  1 failed (1)
     Tests  no tests
(the module ../../src/js/notifications.js did not exist)
[desktop-light] › tests\e2e\inbox.spec.js:143:5 › inbox › opens a read notification without marking it read again
[desktop-light] › tests\e2e\inbox.spec.js:178:5 › inbox › discards one notification and moves the focus to the next card
[desktop-light] › tests\e2e\inbox.spec.js:220:5 › inbox › clears all notifications from the Danger zone after a confirmation
[... 9 lines omitted ...]
```

### New tests after the implementation

Command: `npx vitest run tests/unit/notifications.test.js`, exit 0.
Command: `npx playwright test tests/e2e/inbox.spec.js` (four projects: desktop and mobile, light and dark), exit 0.
Command: `npx eslint .`, exit 0.

```text
 Test Files  1 passed (1)
      Tests  24 passed (24)
  ✓  72 [mobile-dark] › tests\e2e\inbox.spec.js:243:5 › inbox › keeps the notifications and says so when clearing fails (667ms)
  72 passed (23.9s)
eslint exit 0
```

### Completion check

Command: `python scripts/devops.py check`, exit 0 (the first run hit a known flake in `account.spec.js`, fixed and logged).

```text
All 11 markdown files passed linting.
All checks passed!
 Test Files  11 passed (11)
      Tests  158 passed (158)
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 63 passed in 2.10s ==============================
BUILD SUCCESSFUL in 17s
exit 0
```
