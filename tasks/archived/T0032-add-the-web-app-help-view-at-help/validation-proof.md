## Walkthrough & Validation

The Help view at `#/help` builds on the vendored `createHelpPage` pattern and works both signed in and signed out.
It renders separate cards for Application info & support (version and build date from `GET /api/status`), How to play and share scores, Sharing links, Recycle bin, Frequently asked questions (collapsibles with `hidden="until-found"` and Expand All), and one card per release from `GET /api/changelog` (newest first, with status chip, date, optional `Latest` badge, and entries grouped by category).
Screenshots of the finished view: [desktop light](help-desktop-light.png), [mobile light](help-mobile-light.png), [desktop dark](help-desktop-dark.png), and [mobile dark](help-mobile-dark.png). All four rendered HTTP 200 with zero console/page/network errors and zero horizontal overflow, matching the `#help` wireframe while splitting Sharing links, Recycle bin, and each changelog release into separate cards as specified.

### Failing tests before the implementation (TDD)

Command: `npx vitest run tests/unit/help.test.js` in `webapp/`, exit 1.
Command: `npx playwright test tests/e2e/help.spec.js --project=desktop-light` in `webapp/`, exit 1.

```text
 FAIL  tests/unit/help.test.js [ tests/unit/help.test.js ]
Error: Cannot find module '../../src/js/views/help.js' imported from C:/Dev-Projects/hiscores/.plan/work/T0032-add-the-web-app-help-view-at-help/webapp/tests/unit/help.test.js
 Test Files  1 failed (1)
      Tests  no tests
[... 191 lines omitted ...]
  7 failed
    [desktop-light] › tests\e2e\help.spec.js:110:5 › help › works signed out and shows the help cards, version from /api/status, and release cards newest first
    [desktop-light] › tests\e2e\help.spec.js:161:5 › help › works signed in without errors
    [desktop-light] › tests\e2e\help.spec.js:175:5 › help › filters cards by topic chip and applies the initial topic query parameter
    [desktop-light] › tests\e2e\help.spec.js:200:5 › help › searches help cards, expands matching FAQ items, and shows an empty state on no match
    [desktop-light] › tests\e2e\help.spec.js:220:5 › help › toggles FAQ questions individually and with Expand All / Collapse All
    [desktop-light] › tests\e2e\help.spec.js:240:5 › help › shows an empty message when the server has no changelog (404)
    [desktop-light] › tests\e2e\help.spec.js:251:5 › help › offers independent retries when status or changelog fails to load
```

### New tests after the implementation

Command: `npx eslint .`, exit 0.
Command: `npx vitest run tests/unit/help.test.js tests/unit/precache.test.js` in `webapp/`, exit 0.
Command: `npx playwright test tests/e2e/help.spec.js` in `webapp/`, exit 0.

```text
 ✓ tests/unit/precache.test.js (1 test) 15ms
 ✓ tests/unit/help.test.js (12 tests) 70ms

 Test Files  2 passed (2)
      Tests  13 passed (13)
[... 24 lines omitted ...]
  ✓  26 [mobile-dark] › tests\e2e\help.spec.js:220:5 › help › toggles FAQ questions individually and with Expand All / Collapse All (1.2s)
  ✓  27 [mobile-dark] › tests\e2e\help.spec.js:240:5 › help › shows an empty message when the server has no changelog (404) (837ms)
  ✓  25 [mobile-dark] › tests\e2e\help.spec.js:200:5 › help › searches help cards, expands matching FAQ items, and shows an empty state on no match (1.8s)
  ✓  28 [mobile-dark] › tests\e2e\help.spec.js:251:5 › help › offers independent retries when status or changelog fails to load (844ms)

  28 passed (17.0s)
```

### Completion check

Command: `python scripts/devops.py check`, exit 0.

```text
All 11 markdown files passed linting.
All checks passed!
BUILD SUCCESSFUL in 1s
integrity: PASS
conformance: PASS
integrity: PASS
conformance: PASS
 Test Files  12 passed (12)
      Tests  170 passed (170)
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 63 passed in 2.07s ==============================
[... 572 lines omitted ...]
  508 passed (2.2m)
  64 passed (18.3s)
BUILD SUCCESSFUL in 17s
```
