# Validation Proof: T0004

## Walkthrough & Validation

### Red phase (tests written before the code)
Command: `npx vitest run` (webapp/, before api.js, auth.js, and router.js existed in their new form). Observed summary line:

```text
      Tests  37 failed | 3 passed (40)
```

### Green phase: npx eslint .

```text
exit 0
```

### Green phase: npm run -s check:design

```text
integrity: PASS
conformance: PASS
exit 0
```

### Green phase: npx vitest run

```text
 RUN  v5.1.2 C:/Dev-Projects/hiscores/.plan/work/T0004-implement-spa-shell-auth-sign-in-flow-and/webapp
 Test Files  5 passed (5)
      Tests  68 passed (68)
   Start at  12:22:45
   Duration  361ms (import 40%, tests 29%, worker 17%, transform 13%, environment 1%)
exit 0
```

### Green phase: npx playwright test (4 projects: desktop and mobile, light and dark)

```text
  ✓  30 [mobile-light] › tests\e2e\smoke.spec.js:74:5 › serves /demo/visual-style-gallery.html without errors (521ms)
  ✓  28 [mobile-light] › tests\e2e\smoke.spec.js:57:1 › installs the service worker with every precached file (938ms)
  ✓  31 [mobile-dark] › tests\e2e\auth.spec.js:62:1 › refuses a return with a state this tab did not send (1.1s)
  ✓  32 [mobile-dark] › tests\e2e\auth.spec.js:54:1 › returns to the route the sign-in started from (1.5s)
  ✓  35 [mobile-dark] › tests\e2e\auth.spec.js:84:1 › tells the user when the session has expired and loads the public page again (807ms)
  ✓  33 [mobile-dark] › tests\e2e\auth.spec.js:39:1 › signs in through Auth and shows the account menu (2.1s)
  ✓  34 [mobile-dark] › tests\e2e\auth.spec.js:73:1 › signs out and forgets the session (2.0s)
  ✓  36 [mobile-dark] › tests\e2e\smoke.spec.js:32:1 › shows the shell styled by the design system, without errors or horizontal scrolling (657ms)
  ✓  39 [mobile-dark] › tests\e2e\smoke.spec.js:74:5 › serves /offline.html without errors (664ms)
  ✓  37 [mobile-dark] › tests\e2e\smoke.spec.js:57:1 › installs the service worker with every precached file (978ms)
  ✓  40 [mobile-dark] › tests\e2e\smoke.spec.js:74:5 › serves /demo/visual-style-gallery.html without errors (667ms)
  ✓  38 [mobile-dark] › tests\e2e\smoke.spec.js:65:1 › switches the theme from the settings view (938ms)
  40 passed (20.5s)
exit 0
```

### python scripts/devops.py check

Fails only on a lint issue that exists without this task: README.md links PLAN.md, which the task worktree does not hold. The Java steps did not run because lint-markdown fails first; no Java file changed.

```text
Command: C:\Users\giova\AppData\Local\Programs\Python\Python315\Scripts\lint-markdown.EXE check --offline
Process ID: 25812
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished lint-markdown check in 0.1s with status: failed
**[ERROR]** Finished devops check in 0.6s with status: failed
exit 1
```

### Visual verification
- Signed-in dashboard with the account menu open, desktop dark: [after-desktop-dark-menu.png](after-desktop-dark-menu.png)
- Same, mobile light: [after-mobile-light-menu.png](after-mobile-light-menu.png)
- Console errors, page errors, failed requests, and 4xx/5xx responses are asserted empty in tests/e2e/smoke.spec.js; the screenshot run asserted no console or page errors.
- Before, from commit c1a6b06 (skeleton shell with sidebar and status line): [before-desktop-dark.png](before-desktop-dark.png), [before-mobile-light.png](before-mobile-light.png)

### Root cause note
First e2e runs failed intermittently: the service worker answered `/api/` GETs itself, so Playwright route mocks missed them once the worker controlled the page. The worker now leaves `/api/` requests to the page, which is also right in production.
