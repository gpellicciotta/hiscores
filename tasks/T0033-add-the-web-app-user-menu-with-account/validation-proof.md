## Walkthrough & Validation

### Summary of Changes
- Updated `webapp/src/js/shell.js` with exported helpers (`isAdmin`, `menuEntries`, `sidebarEntries`, `bellLabel`), the user menu (`Account`, `Recycle bin`, admin-only `Admin Console` opening `/admin/`, and `Help` last), the admin-only bottom sidebar link, and the inbox bell with unread badge and `aria-current="page"` tracking.
- Updated `webapp/src/js/main.js` to refresh the unread badge on signed-in load, after sign-in, and every 60 seconds while the tab is visible via `attachAutoRefresh`, and to stop polling on sign-out or expiry.
- Updated `webapp/src/js/views/inbox.js` so marking read, discarding, opening, or clearing notifications updates the bell badge immediately.
- Updated `webapp/src/css/app.css` to pin top-bar actions to the right edge (`padding-inline-end: max(var(--gutter), env(safe-area-inset-right))`) and style the round account button avatar with `--color-primary` / `--color-on-primary`.
- Bumped `VERSION` to `11` in `webapp/src/service-worker.js`, updated `CHANGELOG.md` and `docs/specs/visual-style-guide.md`, and added unit (`webapp/tests/unit/shell.test.js`) and Playwright (`webapp/tests/e2e/shell.spec.js`) tests.

### Visual Verification
Compared the running screen against [wireframe-user-menu.png](wireframe-user-menu.png) at phone (390×844) and desktop (1440×900) widths in light and dark themes:
- Before: [before-desktop-light.png](before-desktop-light.png), [before-phone-light.png](before-phone-light.png)
- After: [after-desktop-light.png](after-desktop-light.png), [after-phone-light.png](after-phone-light.png), [after-desktop-dark.png](after-desktop-dark.png), [after-phone-dark.png](after-phone-dark.png)

### Red Phase: Failing Unit Tests
Command: `npx.cmd vitest run tests/unit/shell.test.js` (in `webapp/`)
Exit code: `1`

```text
 RUN  v5.1.2 C:/Dev-Projects/hiscores/.plan/work/T0033-add-the-web-app-user-menu-with-account/webapp

 ❯ tests/unit/shell.test.js (10 tests | 9 failed) 22ms
   ✓ displayName (1)
     ✓ prefers the trimmed name and falls back to the email 4ms
   ❯ isAdmin (1)
     × is true only when the user realms include admin 7ms
   ❯ menuEntries (3)
     × returns no menu entries for a signed-out visitor 1ms
     × builds Account, Recycle bin, and Help last for a plain user without Admin Console or Sign out 1ms
     × includes Admin Console before Help for an admin 1ms
   ❯ sidebarEntries (3)
     × returns empty lists for a signed-out visitor 1ms
     × builds the three main links and no end links for a plain user 1ms
     × adds Admin Console in the end list for an admin 1ms
   ❯ bellLabel (2)
     × names the inbox without a count when none are unread 1ms
     × includes the unread count when positive 1ms
[... 102 lines omitted ...]
 Test Files  1 failed (1)
      Tests  9 failed | 1 passed (10)
```

### Red Phase: Failing Playwright Tests
Command: `npx.cmd playwright test tests/e2e/shell.spec.js --project=desktop-light --reporter=line` (in `webapp/`, with `NO_PROXY=127.0.0.1,localhost`)
Exit code: `1`

```text
Running 8 tests using 4 workers
[... 140 lines omitted ...]
  7 failed
    [desktop-light] › tests\e2e\shell.spec.js:96:5 › user menu and notification bell › shows the bell with its unread badge, opens the inbox, and clears the badge when none are unread 
    [desktop-light] › tests\e2e\shell.spec.js:113:5 › user menu and notification bell › hides the unread badge when all notifications are read 
    [desktop-light] › tests\e2e\shell.spec.js:125:5 › user menu and notification bell › shows Account, Recycle bin, and Help in the menu for a plain user, with no Admin Console or Sign out 
    [desktop-light] › tests\e2e\shell.spec.js:162:5 › user menu and notification bell › shows Admin Console in the menu before Help and at the bottom of the sidebar only for an admin 
    [desktop-light] › tests\e2e\shell.spec.js:189:5 › user menu and notification bell › keeps the account button at the right edge at 1920 px width 
    [desktop-light] › tests\e2e\shell.spec.js:204:5 › user menu and notification bell › refreshes the bell badge after sign-in 
    [desktop-light] › tests\e2e\shell.spec.js:227:5 › user menu and notification bell › refreshes the unread count every minute while visible 
  1 passed (15.9s)
```

### Green Phase: New Shell Unit and Playwright Tests
Command: `npx.cmd vitest run tests/unit/shell.test.js` (in `webapp/`)
Exit code: `0`

```text
 RUN  v5.1.2 C:/Dev-Projects/hiscores/.plan/work/T0033-add-the-web-app-user-menu-with-account/webapp

 ✓ tests/unit/shell.test.js (10 tests) 10ms

 Test Files  1 passed (1)
      Tests  10 passed (10)
```

Command: `npx.cmd playwright test tests/e2e/shell.spec.js --reporter=line` (in `webapp/`, with `NO_PROXY=127.0.0.1,localhost`)
Exit code: `0`

```text
Running 32 tests using 4 workers
[... 32 lines omitted ...]
  32 passed (17.3s)
```

### Full Verification Suite
Command: `$env:NO_PROXY='127.0.0.1,localhost'; C:\Dev-Projects\hiscores\.venv\Scripts\python.exe scripts/devops.py check`
Exit code: `0`

```text
All 11 markdown files passed linting.
All checks passed!
10 files already formatted
[... 20 lines omitted ...]
BUILD SUCCESSFUL in 1s
> hiscores-webapp@0.1.2-pre lint
> eslint .
> hiscores-admin@0.1.2-pre lint
> eslint .
> hiscores-webapp@0.1.2-pre check:design
integrity: PASS
conformance: PASS
> hiscores-admin@0.1.2-pre check:design
integrity: PASS
conformance: PASS
> hiscores-webapp@0.1.2-pre test
 Test Files  13 passed (13)
      Tests  180 passed (180)
> hiscores-admin@0.1.2-pre test
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 63 passed in 2.00s ==============================
[... 545 lines omitted ...]
  540 passed (2.3m)
[... 69 lines omitted ...]
  64 passed (17.5s)
[... 4672 lines omitted ...]
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 17s
18 actionable tasks: 8 executed, 1 from cache, 9 up-to-date
```
