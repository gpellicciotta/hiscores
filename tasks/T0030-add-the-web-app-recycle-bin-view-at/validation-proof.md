## Walkthrough & Validation

The Recycle bin view at `#/bin` lists deleted games and scores, restores them, deletes them for good, and empties the bin from a Danger zone.
Screenshots: [phone](recycle-bin-mobile-light.png), [desktop](recycle-bin-desktop-light.png).

### Failing tests before the implementation

Command: `npx vitest run tests/unit/recycle-bin.test.js` (exit 1)

```text
 Test Files  1 failed (1)
      Tests  no tests
```

Command: `npx playwright test tests/e2e/recycle-bin.spec.js --project=desktop-light` (exit 1)

```text
[... 4 lines omitted ...]
    [desktop-light] › tests\e2e\recycle-bin.spec.js:211:5 › recycle bin › keeps everything when emptying is cancelled
    [desktop-light] › tests\e2e\recycle-bin.spec.js:219:5 › recycle bin › the account menu links to the recycle bin
```

### Passing tests after the implementation

Command: `npx playwright test tests/e2e/recycle-bin.spec.js` (exit 0)

```text
  ✓  68 [mobile-dark] › tests\e2e\recycle-bin.spec.js:219:5 › recycle bin › the account menu links to the recycle bin (798ms)

  68 passed (23.5s)
```

Command: `python scripts/devops.py check` (exit 0)

```text
All 11 markdown files passed linting.
All checks passed!
 Test Files  10 passed (10)
      Tests  134 passed (134)
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 63 passed in 1.90s ==============================
  408 passed (1.7m)
  64 passed (18.1s)
```

The phone screenshot shows the three filter options on one row and rows whose second line starts under the first.
