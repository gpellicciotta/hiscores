## Walkthrough & Validation

### Summary
- Recycle bin: find field, type filter, checkboxes with Shift ranges, days left, and batch Restore {n} and Delete {n} permanently.
- Recycle bin: Empty recycle bin moved to the three-dot menu with an inline toolbar question; Danger zone removed.
- Inbox: sticky toolbar with Select all, count, Mark read, and Discard; cards keep only Open; Danger zone removed.
- Inbox: bulk actions use `POST /api/notifications/read` and `/discard`; the open view refreshes every minute.
- API client: `restoreBinEntries`, `purgeBinEntries`, `markNotificationsRead`, `discardNotifications`, split into batches of 200.
- Screenshots: [screenshots/](screenshots/) holds before and after captures for four projects.

### Red: new unit tests before the rebuild

Command: `npx vitest run tests/unit/recycle-bin.test.js tests/unit/api.test.js` in `webapp/` (exit 1)

```text
 ❯ tests/unit/api.test.js (51 tests | 7 failed) 36ms
 ❯ tests/unit/recycle-bin.test.js (25 tests | 17 failed) 31ms
⎯⎯⎯⎯⎯⎯ Failed Tests 24 ⎯⎯⎯⎯⎯⎯⎯
 FAIL  tests/unit/api.test.js > createApiClient endpoints > restoreBinEntries calls [object Object] POST
 FAIL  tests/unit/api.test.js > createApiClient batch routes > splits more than 200 items into several requests and merges their answers
 FAIL  tests/unit/recycle-bin.test.js > describeDeletion > counts the calendar days since the deletion and the days left
 FAIL  tests/unit/recycle-bin.test.js > matchEntries > finds text in the description, ignoring case, accents, and surrounding spaces
 FAIL  tests/unit/recycle-bin.test.js > select > extends a ranged click from the anchor to the row, in either direction
[... 19 lines omitted ...]
```

### Red: new browser tests before the rebuild

Command: `npx playwright test tests/e2e/recycle-bin.spec.js tests/e2e/inbox.spec.js --project desktop-light --reporter=line` in `webapp/` (exit 1)

```text
  21 failed
    [desktop-light] › tests\e2e\inbox.spec.js:98:5 › inbox › lists each notification as a card with its title, message, time, unread mark, and only Open
    [desktop-light] › tests\e2e\inbox.spec.js:132:5 › inbox › heads the cards with a sticky toolbar that holds Select all, the count, and the bulk actions
    [desktop-light] › tests\e2e\inbox.spec.js:186:5 › inbox › marks the selected unread notifications read in one batch
    [desktop-light] › tests\e2e\inbox.spec.js:198:5 › inbox › discards selected notifications in one batch
    [desktop-light] › tests\e2e\inbox.spec.js:237:5 › inbox › shows new notifications while it stays open, keeping the selection
    [desktop-light] › tests\e2e\recycle-bin.spec.js:125:5 › recycle bin › finds entries by text, counts the matches, and resets
    [desktop-light] › tests\e2e\recycle-bin.spec.js:148:5 › recycle bin › filters entries and restores a selection in one batch
    [desktop-light] › tests\e2e\recycle-bin.spec.js:193:5 › recycle bin › deletes a selection in one batch after an inline question
    [desktop-light] › tests\e2e\recycle-bin.spec.js:279:5 › recycle bin › empties the bin from the three-dot menu after an inline question
[... 12 lines omitted ...]
  18 passed (6.0m)
```

### Green: both browser specs in all four projects

Command: `npx playwright test tests/e2e/recycle-bin.spec.js tests/e2e/inbox.spec.js --reporter=line` in `webapp/` (exit 0)

```text
[... 154 progress lines omitted ...]
[153/156] [mobile-dark] › tests\e2e\recycle-bin.spec.js:270:5 › recycle bin › keeps the row and reports a failed permanent deletion
  156 passed (49.4s)
```

### Completion check

Command: `python scripts/devops.py check` (exit 1, at the pre-existing script test failure below)

```text
Command: "C:\Program Files\nodejs\npm.CMD" run test
> hiscores-webapp@0.2.1-pre test
> vitest run
 Test Files  17 passed (17)
      Tests  233 passed (233)
Command: "C:\Program Files\nodejs\npm.CMD" run test
> hiscores-admin@0.2.1-pre test
> vitest run
 Test Files  5 passed (5)
      Tests  38 passed (38)
Command: C:\Users\giova\AppData\Local\Programs\Python\Python315\python.exe -m pytest scripts/tests
E       AttributeError: 'super' object has no attribute 'set_version'. Did you mean '.sync_versions' instead of '.set_version'?
FAILED scripts\tests\test_devops.py::test_set_version_dry_run_changes_no_file
FAILED scripts\tests\test_devops.py::test_set_version_also_sets_the_manifests_and_client_version_constants
FAILED scripts\tests\test_devops.py::test_set_version_leaves_the_manifests_alone_when_the_version_is_invalid
======================== 3 failed, 63 passed in 2.21s =========================
**[ERROR]** Finished devops check in 14.4s with status: failed
```

Lint, design checks, and both unit suites passed before the stop.
The script test failure also occurs on `main`, unchanged by this task: support-python 3.1.0 renamed `set_version`.
Follow-up T0441 tracks it.
The steps after it ran separately, below.

### Remaining check steps: slow tests, browser suites, and Gradle build

Command: `python scripts/devops.py test --slow` (exit 0)

```text
Command: C:\Dev-Projects\hiscores\.plan\work\T0042-rebuild-the-recycle-bin-and-inbox-views-on\gradlew.bat --console=plain slowTest
BUILD SUCCESSFUL in 3s
Command: "C:\Program Files\nodejs\npm.CMD" run test:slow
[... 674 progress lines omitted ...]
  636 passed (3.0m)
Command: "C:\Program Files\nodejs\npm.CMD" run test:slow
[... 86 progress lines omitted ...]
  64 passed (18.8s)
```

Command: `python scripts/devops.py build` (exit 0)

```text
Command: C:\Dev-Projects\hiscores\.plan\work\T0042-rebuild-the-recycle-bin-and-inbox-views-on\gradlew.bat --console=plain build
[... 4578 test lines omitted ...]
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 14s
18 actionable tasks: 7 executed, 1 from cache, 10 up-to-date
```

### Review Round 1 Rework
Fixed the blocking finding and both non-blocking findings of [review-findings-1.md](review-findings-1.md).
- The row question replaces Restore and takes a line of its own below `36rem`, as in Todos.
- Each redraw destroys the row question controllers of the rows it replaces, through view-owned builders.
- The inbox starts its background refresh only after a successful first load.

Red: `npx playwright test tests/e2e/recycle-bin.spec.js -g "fits the row question"` (exit 1) before the CSS fix.

```text
    Locator:  locator('li[data-bin-type="score"][data-bin-id="12"]').getByRole('button', { name: 'Restore Hilde · 4,200 in Snake' })
    Expected: hidden
    Received: visible
  4 failed
    [desktop-light] › tests\e2e\recycle-bin.spec.js:260:5 › recycle bin › fits the row question inside the screen and hides Restore while it asks
    [desktop-dark] › tests\e2e\recycle-bin.spec.js:260:5 › recycle bin › fits the row question inside the screen and hides Restore while it asks
    [mobile-light] › tests\e2e\recycle-bin.spec.js:260:5 › recycle bin › fits the row question inside the screen and hides Restore while it asks
    [mobile-dark] › tests\e2e\recycle-bin.spec.js:260:5 › recycle bin › fits the row question inside the screen and hides Restore while it asks
```

Red: `npx playwright test tests/e2e/inbox.spec.js -g "does not refresh the inbox"` (exit 1) before the inbox fix.

```text
    Error: expect(received).toBe(expected) // Object.is equality
    Expected: 3
    Received: 4
  4 failed
    [desktop-light] › tests\e2e\inbox.spec.js:157:5 › inbox › does not refresh the inbox in the background after it could not be loaded
    [desktop-dark] › tests\e2e\inbox.spec.js:157:5 › inbox › does not refresh the inbox in the background after it could not be loaded
    [mobile-light] › tests\e2e\inbox.spec.js:157:5 › inbox › does not refresh the inbox in the background after it could not be loaded
    [mobile-dark] › tests\e2e\inbox.spec.js:157:5 › inbox › does not refresh the inbox in the background after it could not be loaded
```

Green: `npx playwright test tests/e2e/recycle-bin.spec.js tests/e2e/inbox.spec.js` (exit 0).

```text
[163/164] [mobile-dark] › tests\e2e\recycle-bin.spec.js:317:5 › recycle bin › keeps everything and returns to the menu button when emptying is kept
[164/164] [mobile-dark] › tests\e2e\recycle-bin.spec.js:328:5 › recycle bin › the account menu links to the recycle bin
  164 passed (53.8s)
```

Green: `npm run lint` (exit 0), `npx vitest run` (exit 0), and `npm run check:design` (exit 0) in `webapp/`.

```text
> hiscores-webapp@0.2.1-pre lint
> eslint .
 Test Files  17 passed (17)
      Tests  233 passed (233)
integrity: PASS
conformance: PASS
```

Row question at 390 px: [before](screenshots/before-bin-row-question-mobile-light.png), [after](screenshots/after-bin-row-question-mobile-light.png).
At 1440 px: [before](screenshots/before-bin-row-question-desktop-light.png), [after](screenshots/after-bin-row-question-desktop-light.png).
