## Walkthrough & Validation
Verification of T0444 in the task worktree, Chromium through Playwright, all four projects (1440 and 390 px, light and dark).

### Red Phase: Unit Tests
Command: `npm --prefix webapp test -- tests/unit/shell.test.js tests/unit/account.test.js` (exit code 1)

```text
[... 6 lines omitted ...]

 ❯ tests/unit/account.test.js (11 tests | 3 failed) 47ms
   ❯ settingsCardNames (3)
     × offers visitors the account card before appearance 10ms
     × puts the account card first and the danger zone last for a signed-in user 3ms
     × leaves the danger zone out for an account marked for deletion 2ms
 ❯ tests/unit/shell.test.js (23 tests | 2 failed) 31ms
   ❯ menuEntries (3)
     × includes Admin Console with the Auth shield before Help for an admin 12ms
   ❯ sidebarEntries (3)
     × adds Admin Console with the Auth shield in the end list for an admin 3ms
[... 130 lines omitted ...]
 Test Files  2 failed (2)
      Tests  5 failed | 29 passed (34)
[... 3 lines omitted ...]
```

### Red Phase: Completion Check
Command: `npm --prefix webapp run test:slow -- shell.spec.js account.spec.js` (exit code 1)

```text
[... 375 lines omitted ...]
  10) [desktop-dark] › tests\e2e\account.spec.js:55:1 › shows the account card first, then appearance, and the danger zone last

    Error: expect(locator).toHaveText(expected) failed

    Locator: locator('[data-account-cards] > section > h2')
    Timeout: 5000ms
    - Expected  - 1
    + Received  + 1

      Array [
    -   "Account",
        "Appearance",
        "Danger zone",
    +   "Account",
[... 51 lines omitted ...]
  12) [desktop-dark] › tests\e2e\shell.spec.js:137:5 › menu items › gives user menu items a hover ground as clear as in Todos, also on the current route

    Error: expect(received).toBeGreaterThanOrEqual(expected)

    Expected: >= 1.220375898021852
    Received:    1.1321189343886102
[... 32 lines omitted ...]
  14) [desktop-dark] › tests\e2e\shell.spec.js:166:5 › menu items › shows link and button items of a game menu alike, without underline, with a clear hover ground

    Error: expect(received).toEqual(expected) // deep equality

    - Expected  - 1
    + Received  + 1

    @@ -1,8 +1,8 @@
      Object {
        "color": "rgb(244, 247, 249)",
    -   "decoration": "none",
    +   "decoration": "underline",
[... 36 lines omitted ...]
  16) [desktop-dark] › tests\e2e\shell.spec.js:219:5 › menu items › shows the Auth shield for Admin Console in the user menu and the side bar
[... 1 lines omitted ...]
    Error: expect(locator).toHaveAttribute(expected) failed
[... 1 lines omitted ...]
    Locator:  getByRole('menuitem', { name: 'Admin Console' }).locator('svg.icon use')
    Expected: "img/icons.svg#icon-admin"
    Received: "vendor/design/looks/bright/icons.svg#icon-settings"
[... 440 lines omitted ...]
  32 failed
[... 32 lines omitted ...]
  92 passed (1.9m)
```

### Green Phase: Unit Tests
Command: `npm --prefix webapp test` (exit code 0)

```text
 Test Files  17 passed (17)
      Tests  243 passed (243)
```

### Lint and Design Check
Command: `npm --prefix webapp run lint` (exit code 0)

```text
> hiscores-webapp@0.2.1-pre lint
> eslint .
```

Command: `npm --prefix webapp run check:design` (exit code 0)

```text
> hiscores-webapp@0.2.1-pre check:design
> node src/vendor/design/bin/check.mjs
integrity: PASS
conformance: PASS
src/css/app.css: fixed or sticky position outside shell
```

The sticky-position line is a warning that `main` at `26e1937` also prints; it comes from the Inbox toolbar.

### Green Phase: Completion Check
Command: `npm --prefix webapp run test:slow -- shell.spec.js account.spec.js` (exit code 0)

```text
[... 38 lines omitted ...]
  ✓   32 [desktop-dark] › tests\e2e\account.spec.js:43:1 › asks a visitor to sign in (609ms)
  ✓   33 [desktop-dark] › tests\e2e\account.spec.js:55:1 › shows the account card first, then appearance, and the danger zone last (748ms)
[... 5 lines omitted ...]
  ✓   40 [desktop-dark] › tests\e2e\account.spec.js:162:1 › shows a marked account with the recovery notice on load (500ms)
[... 2 lines omitted ...]
  ✓   42 [desktop-dark] › tests\e2e\shell.spec.js:137:5 › menu items › gives user menu items a hover ground as clear as in Todos, also on the current route (825ms)
  ✓   43 [desktop-dark] › tests\e2e\shell.spec.js:156:5 › menu items › gives the visitor menu items the same clear hover ground (588ms)
  ✓   44 [desktop-dark] › tests\e2e\shell.spec.js:166:5 › menu items › shows link and button items of a game menu alike, without underline, with a clear hover ground (802ms)
  ✓   45 [desktop-dark] › tests\e2e\shell.spec.js:195:5 › menu items › keeps the danger item readable on its hover and pressed grounds (763ms)
  ✓   46 [desktop-dark] › tests\e2e\shell.spec.js:219:5 › menu items › shows the Auth shield for Admin Console in the user menu and the side bar (510ms)
[... 79 lines omitted ...]
  124 passed (46.3s)
```

### Full Web App Suite
Command: `npm --prefix webapp run test:slow` (exit code 0)

```text
[... 93 lines omitted ...]
  -   88 [desktop-light] › tests\e2e\review-instance.spec.js:84:5 › shows the dataset in every signed-in view at 390 px
  -   89 [desktop-light] › tests\e2e\review-instance.spec.js:101:5 › shows the dataset users and games in the Admin Console at 390 px
  -   90 [desktop-light] › tests\e2e\review-instance.spec.js:84:5 › shows the dataset in every signed-in view at 1280 px
[... 604 lines omitted ...]
  24 skipped
  668 passed (3.6m)
```

The 24 skipped cases are `review-instance.spec.js`; they skip without `HISCORES_REVIEW_URL`, as on `main`.

### Markdown Lint
Command: `lint-markdown check --offline` (exit code 0)

```text
All 13 markdown files passed linting.
```

### Contrast Values
Computed with the WCAG formula from the hex values (node), before choosing the dark hover value.

```text
todos light 1.096 todos dark 1.220
bright light now 1.046 dark now 1.132
new dark slate-800 1.395
text light 16.286 danger light 5.940
text dark 9.696 danger dark 3.784
red300 on 800 5.480 red800 on f1f5f9 7.580 red400 on 900 5.278
```

Danger text in red-400 on slate-800 is 3.78:1, so hovered and pressed danger items use `--color-danger-hover`.

### Visual Comparison
Captured with `screens.spec.js`, copied into `webapp/tests/e2e` for each run and removed afterward.
Each run had no console errors, page errors, or 400+ responses; the spec fails on any of them.
Each shot signs in an admin who owns Snake; the menus show a hovered item.

| View      | Width | Theme | Before                                                  | After                                                 |
| :-------- | :---- | :---- | :------------------------------------------------------ | :---------------------------------------------------- |
| user-menu | 390   | light | [before](before-user-menu-390-light.png)                | [after](after-user-menu-390-light.png)                |
| user-menu | 390   | dark  | [before](before-user-menu-390-dark.png)                 | [after](after-user-menu-390-dark.png)                 |
| user-menu | 1280  | light | [before](before-user-menu-1280-light.png)               | [after](after-user-menu-1280-light.png)               |
| user-menu | 1280  | dark  | [before](before-user-menu-1280-dark.png)                | [after](after-user-menu-1280-dark.png)                |
| game-menu | 390   | light | [before](before-game-menu-390-light.png)                | [after](after-game-menu-390-light.png)                |
| game-menu | 390   | dark  | [before](before-game-menu-390-dark.png)                 | [after](after-game-menu-390-dark.png)                 |
| game-menu | 1280  | light | [before](before-game-menu-1280-light.png)               | [after](after-game-menu-1280-light.png)               |
| game-menu | 1280  | dark  | [before](before-game-menu-1280-dark.png)                | [after](after-game-menu-1280-dark.png)                |
| settings  | 390   | light | [before](before-settings-390-light.png)                 | [after](after-settings-390-light.png)                 |
| settings  | 390   | dark  | [before](before-settings-390-dark.png)                  | [after](after-settings-390-dark.png)                  |
| settings  | 1280  | light | [before](before-settings-1280-light.png)                | [after](after-settings-1280-light.png)                |
| settings  | 1280  | dark  | [before](before-settings-1280-dark.png)                 | [after](after-settings-1280-dark.png)                 |

Wireframes after the change: [Settings](after-wireframe-settings-1280-light.png) and [user menu](after-wireframe-user-menu-1280-light.png).

Observed differences:
- User menu: the hovered item ground is visible in both themes; Admin Console shows the Auth shield.
- Game menu: Edit game, Sharing tokens, and Add score lose the underline and match Show top 10.
- Settings: Account comes first, Appearance follows, and the Danger zone sits last.
- Side bar: Admin Console shows the shield at 1280 px; rows and side bar hover are unchanged.
