## Walkthrough & Validation

The Admin Console now has real Overview, Users, Games, Tokens, Logs, and Changelog screens.
Overview, Users, Tokens, Logs, and Changelog mount the vendored support.webapp screens behind adapters in `admin/js/adapters.js`.
Games is a custom screen in `admin/js/games.js`.

### Red phase: tests written before the code

Command: `npx vitest run` in `admin/`, exit code 1.

```text
 ❯ tests/unit/games.test.js:2:1
      1| import { describe, expect, it } from 'vitest';
      2| import { filterGames, tokenUse } from '../../js/games.js';
       | ^
      3|
      4| const GAMES = [

⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯[2/3]⎯

 FAIL  tests/unit/screens.test.js > createScreens > needs an API client
AssertionError: expected function to throw an error, but it didn't
 ❯ tests/unit/screens.test.js:39:39

 Test Files  3 failed | 2 passed (5)
      Tests  1 failed | 13 passed (14)
```

Command: `npx vitest run tests/unit/api.test.js` in `webapp/`, exit code 1.

```text
[... lines omitted ...]
 Test Files  1 failed (1)
      Tests  4 failed | 38 passed (42)
```

### Green phase: fast suites

Command: `npx vitest run` in `admin/`, exit code 0.

```text
 RUN  v5.1.2 C:/Dev-Projects/hiscores/.plan/work/T0006-implement-desktop-admin-console-ui-at-admin-for/admin

 Test Files  5 passed (5)
      Tests  38 passed (38)
   Start at  16:14:29
   Duration  775ms (transform 54%, import 29%, worker 12%, tests 4%)
```

Command: `npx vitest run` in `webapp/`, exit code 0.

```text
 Test Files  6 passed (6)
      Tests  93 passed (93)
   Start at  16:10:52
   Duration  718ms (tests 39%, import 35%, worker 14%, transform 11%)
```

Command: `npx eslint .` in `admin/` and in `webapp/`, exit code 0 for both, no output.
Command: `npm run check:design` in `admin/`, exit code 0.

```text
integrity: PASS
conformance: PASS
```

### Green phase: slow suites (Playwright, light and dark)

Command: `npx playwright test --reporter=dot` in `admin/`, exit code 0.
It runs 31 checks in each of `desktop-light` and `desktop-dark`: the shell and sign-in checks of the skeleton plus one block per screen.
Every check watches for `console.error`, page errors, failed requests, and responses of 400 or more.

```text
Running 62 tests using 4 workers
······························································
  62 passed (19.6s)
```

Command: `npx playwright test --reporter=line` in `webapp/`, exit code 0, to confirm the API client change broke no view.

```text
[147/148] [mobile-dark] › tests\e2e\views.spec.js:330:5 › navigation › shows the main navigation to signed-in users only
[148/148] [mobile-dark] › tests\e2e\views.spec.js:336:5 › navigation › reaches My games and My scores from the navigation
  148 passed (1.1m)
```

Command: `npx playwright test console.spec.js -g "signs in through Auth" --repeat-each=6`, three runs, exit code 0.

```text
  12 passed (15.4s)
  12 passed (17.1s)
  12 passed (14.6s)
```

### Findings during verification
- A full run once failed the existing sign-in check with `failed .../icons.svg`, a request aborted by `page.reload()`.
  The check now waits for `networkidle` before the reload; 36 repeated runs pass.
- `lint-markdown check --offline` reports only `README.md:41 MD014` for the `PLAN.md` link, which a task worktree lacks. No issue in changed Markdown.
- `python scripts/devops.py check` was not run: the worktree has no `.venv` and the task changes no Java. The JavaScript lint, unit, design, and Playwright steps it runs were run directly above.
- Expected status: the changelog check `says when the server has no CHANGELOG.md` mocks `404 no-changelog`, which the browser logs as a failed resource; it is filtered by status there only.

### Visual verification

All screens were captured at 1440 by 900 in light and dark, from the mocked API.
The page answered HTTP 200 and the watcher found no console errors or failed requests.

Before (placeholder): [overview](screenshots/before-overview.png).

After, light:
[overview](screenshots/after-overview-light.png),
[users](screenshots/after-users-light.png),
[games](screenshots/after-games-light.png),
[game details](screenshots/after-games-details-light.png),
[tokens](screenshots/after-tokens-light.png),
[logs](screenshots/after-logs-light.png),
[changelog](screenshots/after-changelog-light.png).

After, dark:
[overview](screenshots/after-overview-dark.png),
[users](screenshots/after-users-dark.png),
[games](screenshots/after-games-dark.png),
[game details](screenshots/after-games-details-dark.png),
[tokens](screenshots/after-tokens-dark.png),
[logs](screenshots/after-logs-dark.png),
[changelog](screenshots/after-changelog-dark.png).
