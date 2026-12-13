# T0445 Validation Proof

## Walkthrough & Validation

### Red phase
Run in `admin/` after changing `console.spec.js`, before renaming the title.

`npx playwright test console.spec.js` (exit 1)

```text
Running 18 tests using 2 workers

  ✘   1 [desktop-light] › tests\e2e\console.spec.js:21:1 › asks a signed-out visitor to sign in and offers Sign in (5.5s)
  ✘   2 [desktop-light] › tests\e2e\console.spec.js:33:1 › shows the shell with the neutral look, the six screens, and no errors for an admin (5.5s)
[... 7 lines omitted ...]
  ✘  10 [desktop-dark] › tests\e2e\console.spec.js:21:1 › asks a signed-out visitor to sign in and offers Sign in (5.4s)
  ✘  11 [desktop-dark] › tests\e2e\console.spec.js:33:1 › shows the shell with the neutral look, the six screens, and no errors for an admin (5.4s)
[... 7 lines omitted ...]

  1) [desktop-light] › tests\e2e\console.spec.js:21:1 › asks a signed-out visitor to sign in and offers Sign in 

    Error: expect(locator).toHaveText(expected) failed

    Locator:  locator('[data-admin-console-brand]')
    Expected: "Admin Console"
    Received: "Hiscores Admin"
    Timeout:  5000ms
[... 92 lines omitted ...]
  4 failed
    [desktop-light] › tests\e2e\console.spec.js:21:1 › asks a signed-out visitor to sign in and offers Sign in 
    [desktop-light] › tests\e2e\console.spec.js:33:1 › shows the shell with the neutral look, the six screens, and no errors for an admin 
    [desktop-dark] › tests\e2e\console.spec.js:21:1 › asks a signed-out visitor to sign in and offers Sign in 
    [desktop-dark] › tests\e2e\console.spec.js:33:1 › shows the shell with the neutral look, the six screens, and no errors for an admin 
  14 passed (20.8s)
```

Failures 2 to 4 show the same `Expected: "Admin Console"` and `Received: "Hiscores Admin"` lines.

### Green phase
Run in `admin/` after the rename: all Admin Console slow, fast, and lint checks.

`npx playwright test` (exit 0)

```text
Running 64 tests using 2 workers

  ✓   1 [desktop-light] › tests\e2e\console.spec.js:21:1 › asks a signed-out visitor to sign in and offers Sign in (629ms)
[... 63 lines omitted ...]
  ✓  64 [desktop-dark] › tests\e2e\screens.spec.js:352:5 › Changelog › says when the server has no CHANGELOG.md (376ms)

  64 passed (22.4s)
```

`npm test` (exit 0)

```text
 Test Files  5 passed (5)
      Tests  38 passed (38)
```

`npm run lint` (exit 0)

```text
> hiscores-admin@0.2.1-pre lint
> eslint .
```

### Visual verification
A temporary Playwright spec, deleted afterwards, captured the signed-in Overview at 1280 x 800.
It used the e2e API mocks, asserted HTTP 200, and failed on any console error or failed request.
Both runs passed with no problems.

| Theme | Before                                                               | After                                                              |
|-------|----------------------------------------------------------------------|--------------------------------------------------------------------|
| Light | [overview-before-desktop-light.png](overview-before-desktop-light.png) | [overview-after-desktop-light.png](overview-after-desktop-light.png) |
| Dark  | [overview-before-desktop-dark.png](overview-before-desktop-dark.png)   | [overview-after-desktop-dark.png](overview-after-desktop-dark.png)   |

- Before: brand `Hiscores Admin`, title `Overview · Hiscores Admin`.
- After: brand `Admin Console`, title `Overview · Admin Console`; layout otherwise unchanged.
