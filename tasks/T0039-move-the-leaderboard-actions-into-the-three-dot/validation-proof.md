# Validation Proof

## Walkthrough & Validation

Round 1 regression, before the fix: `npx playwright test tests/e2e/views.spec.js --project desktop-light -g "deletes and restores" --timeout 10000` (exit 1).

```text
    Expected: 2
    Received: 1
```

After the fix: `npx playwright test tests/e2e/views.spec.js -g "deletes and restores|pending deletion"` (exit 0).

```text
  8 passed (7.9s)
```

After the fix: `python scripts/devops.py check` (exit 0).

```text
  616 passed (2.7m)
  64 passed (17.7s)
> Task :server:build
BUILD SUCCESSFUL in 5s
18 actionable tasks: 2 executed, 16 up-to-date
```

Command: `npm test -- tests/unit/leaderboard.test.js` (exit 1, before implementation)

```text
 FAIL  tests/unit/leaderboard.test.js > leaderboard permissions > offers deletion only to administrators and the submitting player
TypeError: canDeleteScore is not a function
 FAIL  tests/unit/leaderboard.test.js > leaderboard permissions > offers management actions only to managers and sizes to everyone
TypeError: leaderboardActions is not a function
 Test Files  1 failed (1)
      Tests  2 failed (2)
```

Command: `npx playwright test tests/e2e/views.spec.js --project desktop-light -g "deletes and restores" --timeout 5000` (exit 1, before implementation)

```text
    Error: locator.click: Test timeout of 5000ms exceeded.
    Call log:
      - waiting for getByRole('button', { name: 'Delete score for Hilde' })
  1 failed
```

Command: `npx playwright test tests/e2e/views.spec.js -g leaderboard` (exit 0)

```text
  36 passed (14.4s)
```

Command: `python scripts/devops.py check` (exit 0)

```text
  612 passed (2.8m)
  64 passed (17.7s)
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 15s
18 actionable tasks: 8 executed, 1 from cache, 9 up-to-date
```

Database-backed repository integration tests were skipped by Gradle.

Before and after captures cover light and dark themes at 390 and 1440 pixels. The screenshot harness checked HTTP 200, console errors, exceptions, and failed requests.

![Before mobile light](before-mobile-light.png)
![After mobile light](after-mobile-light.png)
![Before mobile dark](before-mobile-dark.png)
![After mobile dark](after-mobile-dark.png)
![Before desktop light](before-desktop-light.png)
![After desktop light](after-desktop-light.png)
![Before desktop dark](before-desktop-dark.png)
![After desktop dark](after-desktop-dark.png)
