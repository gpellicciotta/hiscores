## Walkthrough & Validation

Command: `npm test -- --run tests/unit/account.test.js` (in `webapp`; exit 1, before implementation)

```text
 ❯ tests/unit/account.test.js (9 tests | 2 failed) 33ms
   × enables saving only for a changed zone on an active account 5ms
   × offers visitors appearance and account cards 1ms

⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯ Failed Tests 2 ⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯

 FAIL  tests/unit/account.test.js > enables saving only for a changed zone on an active account
TypeError: canSaveProfile is not a function
 ❯ tests/unit/account.test.js:5:12
      3|
      4| it('enables saving only for a changed zone on an active account', () =…
      5|     expect(canSaveProfile('UTC', 'UTC', false)).toBe(false);
       |            ^
      6|     expect(canSaveProfile('UTC', 'Europe/Brussels', false)).toBe(true);
      7|     expect(canSaveProfile('UTC', 'Europe/Brussels', true)).toBe(false);

⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯[1/2]⎯

 FAIL  tests/unit/account.test.js > offers visitors appearance and account cards
TypeError: settingsCardNames is not a function
 ❯ tests/unit/account.test.js:11:12
      9|
     10| it('offers visitors appearance and account cards', () => {
     11|     expect(settingsCardNames(null)).toEqual(['Appearance', 'Account']);
       |            ^
     12| });
     13|

⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯[2/2]⎯

 Test Files  1 failed (1)
      Tests  2 failed | 7 passed (9)
   Start at  18:05:27
   Duration  372ms (transform 61%, tests 18%, import 17%, worker 3%)
```

Command: `python scripts/devops.py check` (exit 0)

```text
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 15s
18 actionable tasks: 8 executed, 1 from cache, 9 up-to-date
```

Visual captures: `before-account-*`, `after-account-*`, `before-help-*`, and `after-help-*` in this directory.
Each covers desktop and mobile in light and dark themes. The capture harness checked HTTP status, console, requests, and overflow.

After the final Help text change, command: `npm test` (in `webapp`; exit 0)

```text
 Test Files  17 passed (17)
      Tests  214 passed (214)
   Start at  18:15:00
   Duration  2.07s (import 41%, tests 29%, transform 18%, worker 11%)
```

Command: `npx playwright test tests/e2e/help.spec.js` (in `webapp`; exit 0)

```text
  32 passed (13.9s)
```

Round 1 review regression, command: `npx playwright test tests/e2e/account.spec.js --project=desktop-light --grep "shows the profile" --timeout=10000` (in `webapp`; exit 1, before fix)

```text
    Error: expect(locator).toHaveText(expected) failed

    Locator: locator('[data-account-cards] > section > h2')
    Timeout: 5000ms
    - Expected  - 1
    + Received  + 1

      Array [
        "Appearance",
    -   "Danger zone",
        "Account",
    +   "Danger zone",
      ]
```

Command: `npx playwright test tests/e2e/account.spec.js` (in `webapp`; exit 0)

```text
  40 passed (15.6s)
```

Command: `python scripts/devops.py check` (exit 0; full output in `check-round-2.log`)

```text
> Task :server:spotlessGroovyGradle UP-TO-DATE
> Task :server:spotlessGroovyGradleCheck UP-TO-DATE
> Task :server:spotlessJava UP-TO-DATE
> Task :server:spotlessJavaCheck UP-TO-DATE
> Task :server:spotlessCheck UP-TO-DATE
> Task :server:test UP-TO-DATE
> Task :server:check UP-TO-DATE
> Task :server:build
BUILD SUCCESSFUL in 5s
18 actionable tasks: 2 executed, 16 up-to-date
```
