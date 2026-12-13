## Walkthrough & Validation
Help in the user menu and the visitor menu now draws `img/icons.svg#icon-help`.
That local glyph is the circled question mark of the neutral look that Todos uses.

### Failing test before the change
Command: `npx playwright test shell.spec.js -g "circled question mark"` (in `webapp/`), exit code 1.

```text
    Error: expect(locator).toHaveAttribute(expected) failed

    Locator:  getByRole('menuitem', { name: 'Help' }).locator('svg.icon use')
    Expected: "img/icons.svg#icon-help"
    Received: "vendor/design/looks/bright/icons.svg#icon-help"
    Timeout:  5000ms

  4 failed
    [desktop-light] › tests\e2e\shell.spec.js:233:5 › menu items › shows the circled question mark that Todos uses for Help in the user menu and the visitor menu
    [desktop-dark] › tests\e2e\shell.spec.js:233:5 › menu items › shows the circled question mark that Todos uses for Help in the user menu and the visitor menu
    [mobile-light] › tests\e2e\shell.spec.js:233:5 › menu items › shows the circled question mark that Todos uses for Help in the user menu and the visitor menu
    [mobile-dark] › tests\e2e\shell.spec.js:233:5 › menu items › shows the circled question mark that Todos uses for Help in the user menu and the visitor menu
```

### Completion check
Command: `npm --prefix webapp run test:slow -- shell.spec.js`, exit code 0.

```text
  ✓  87 [mobile-dark] › tests\e2e\shell.spec.js:613:5 › view close button and view menu slot › keeps Escape for an open menu instead of closing the view (613ms)
  ✓  88 [mobile-dark] › tests\e2e\shell.spec.js:626:5 › view close button and view menu slot › fills the view menu slot before the account button and empties it when the view leaves (687ms)

  88 passed (37.6s)
```

### All web app tests
Command: `npm test` (in `webapp/`), exit code 0.

```text
 Test Files  17 passed (17)
      Tests  243 passed (243)
```

Command: `npm run test:slow` (in `webapp/`), exit code 0.

```text
  ✓  694 [mobile-dark] › tests\e2e\views.spec.js:489:5 › my scores › shows a notice without scores (414ms)
  ✓  695 [mobile-dark] › tests\e2e\views.spec.js:498:5 › navigation › shows visitors Games in the wide side bar and no bottom bar (404ms)
  ✓  696 [mobile-dark] › tests\e2e\views.spec.js:507:5 › navigation › reaches My games and My scores from the navigation (540ms)

  24 skipped
  672 passed (3.5m)
```

### Lint
Command: `python scripts/devops.py lint`, exit code 0.

```text
All 13 markdown files passed linting.
All checks passed!
12 files already formatted
BUILD SUCCESSFUL in 5s
> node vendor/design/bin/check.mjs
integrity: PASS
conformance: PASS
```

### Screenshots
Light theme, taken with a throwaway Playwright spec that was not committed.

| Menu         | Width   | Before                                                   | After                                                  |
| :----------- | :------ | :------------------------------------------------------- | :----------------------------------------------------- |
| User menu    | 390 px  | [before](before-user-menu-390.png)                       | [after](after-user-menu-390.png)                       |
| User menu    | 1280 px | [before](before-user-menu-1280.png)                      | [after](after-user-menu-1280.png)                      |
| Visitor menu | 390 px  | [before](before-visitor-menu-390.png)                    | [after](after-visitor-menu-390.png)                    |
| Visitor menu | 1280 px | [before](before-visitor-menu-1280.png)                   | [after](after-visitor-menu-1280.png)                   |
