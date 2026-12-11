## Walkthrough & Validation

### Key Changes
- `shell.js`: nav toggle cycle (open, rail, hidden) with the state stored in `hiscores.nav-state`.
- `shell.js`: side bar resize stored in `hiscores.sidebar-width`, and owned games under My games.
- `shell.js`: top bar close button with Escape, a visitor menu with Settings and Help, and Games for visitors.
- `view-actions.js`: the three-dot view menu slot; `img/icons.svg` holds the local `more-vertical` glyph.
- `main.js`: a `/settings` alias of the Account view, owned games refresh per route, and `viewActions` in the view context.

### Red Phase: Failing Tests Before Implementation
Command: `npx vitest run tests/unit/shell.test.js tests/unit/view-actions.test.js` (exit code 1)

```text
     × gives a signed-out visitor Settings and Help 21ms
     × gives a signed-out visitor Games only 4ms
     × cycles open, rail, and hidden in that order 2ms
     × starts open when nothing is stored, the stored value is unknown, or storage is blocked 1ms
     × remembers every state of the cycle under the app prefix 1ms
     × ignores unknown states and blocked storage when writing 1ms
     × limits the width to 12 to 24 rem with a 16 rem default 9ms
     × clamps to the limits and leaves 24 rem for the main column 1ms
     × reads the stored width, falling back to the default for missing, invalid, or blocked storage 1ms
     × lists the owned games in server order with a leaderboard link and an upper-case monogram 1ms
     × returns nothing for a missing or empty list 2ms
     × gives utility views a named close button back to the last primary route 2ms
     × closes the sharing tokens of a game to its leaderboard 1ms
     × falls back to the dashboard without a primary route 1ms
     × gives primary views no close button 1ms
 FAIL  tests/unit/view-actions.test.js [ tests/unit/view-actions.test.js ]
 Test Files  2 failed (2)
      Tests  15 failed | 8 passed (23)
```

Command: `npx playwright test tests/e2e/shell.spec.js --project=desktop-light --project=mobile-light --reporter=line` (exit code 1)

```text
  1) [desktop-light] › tests\e2e\shell.spec.js:271:5 › side bar › cycles open, rail, and hidden on wide screens and remembers the state after a reload
    Error: expect(locator).toHaveAttribute(expected) failed
  2) [desktop-light] › tests\e2e\shell.spec.js:311:5 › side bar › lists the owned games under My games and marks the shown game current
    Error: expect(locator).toHaveText(expected) failed
  3) [desktop-light] › tests\e2e\shell.spec.js:84:5 › user menu and notification bell › gives a signed-out visitor Sign in and a visitor menu with Settings and Help, with no bell
  4) [desktop-light] › tests\e2e\shell.spec.js:357:5 › view close button and view menu slot › closes a utility view from the top bar or with Escape, back to the last primary view
    Error: expect(locator).toBeVisible() failed
  5) [desktop-light] › tests\e2e\shell.spec.js:400:5 › view close button and view menu slot › fills the view menu slot before the account button and empties it when the view leaves
  6) [desktop-light] › tests\e2e\shell.spec.js:330:5 › side bar › resizes the open side bar with the keyboard and keeps the width after a reload
  7) [mobile-light] › tests\e2e\shell.spec.js:311:5 › side bar › lists the owned games under My games and marks the shown game current
    Error: expect(locator).toHaveText(expected) failed
  8) [mobile-light] › tests\e2e\shell.spec.js:357:5 › view close button and view menu slot › closes a utility view from the top bar or with Escape, back to the last primary view
    Error: expect(locator).toBeVisible() failed
```

### Regression: Stray "null" Text in the Side Bar
The screenshots showed a `null` text node under the side bar lists.
The new assertion failed before the fix.
Command: `npx playwright test tests/e2e/shell.spec.js -g "owned games" --project=desktop-light --reporter=line` (exit code 1)

```text
    - Expected  - 0
    + Received  + 1
    +   "#text",
  1 failed
```

After the fix, command: `npx playwright test tests/e2e/shell.spec.js --reporter=line` (exit code 0)

```text
Running 56 tests using 2 workers

  56 passed (35.0s)
```

### Green Phase: Completion Check (After Round 1 Rework)
Command: `python scripts/devops.py check` (exit code 0, with `NO_PROXY=127.0.0.1,localhost` for Playwright's local loopback health check)

```text
Command: C:\Dev-Projects\hiscores\.plan\work\T0037-add-the-todos-side-bar-three-dot-view\.venv\Scripts\lint-markdown.EXE check --offline
Process ID: 6656
All 12 markdown files passed linting.
[... 39 lines omitted ...]
integrity: PASS
conformance: PASS
[... 4 lines omitted ...]
integrity: PASS
conformance: PASS
[... 2 lines omitted ...]
> hiscores-webapp@0.2.1-pre test
> vitest run
[... 15 lines omitted ...]
 Test Files  14 passed (14)
      Tests  204 passed (204)
[... 6 lines omitted ...]
> hiscores-admin@0.2.1-pre test
> vitest run
[... 6 lines omitted ...]
 Test Files  5 passed (5)
      Tests  38 passed (38)
[... 15 lines omitted ...]
============================= 66 passed in 2.33s ==============================
[... 4 lines omitted ...]
Running 580 tests using 2 workers
[... 579 lines omitted ...]
  ✓  580 [mobile-dark] › tests\e2e\views.spec.js:339:5 › navigation › reaches My games and My scores from the navigation (608ms)
  580 passed (2.9m)
Command: "C:\Program Files\nodejs\npm.CMD" run test:slow
[... 3 lines omitted ...]
Running 64 tests using 2 workers
[... 64 lines omitted ...]
  64 passed (19.9s)
Command: C:\Dev-Projects\hiscores\.plan\work\T0037-add-the-todos-side-bar-three-dot-view\gradlew.bat --console=plain build
[... 29 lines omitted ...]
> Task :server:build
BUILD SUCCESSFUL in 6s
18 actionable tasks: 2 executed, 16 up-to-date
```

### Visual Verification
- A temporary Playwright config served HEAD's `webapp/src` for "before" and the worktree for "after" on localhost.
- The webServer answered HTTP 200 before each run; Playwright started and stopped the static server itself.
- Each capture test failed on console errors, page errors, failed requests, and HTTP 400 or higher; all 24 runs passed.
- The before and after runs each reported `12 passed`.
- No error is exempted: owned games, notifications, status, and changelog were all mocked with 200 answers.

| Screen                      | Before                                                                   | After                                                                  |
| :-------------------------- | :----------------------------------------------------------------------- | :--------------------------------------------------------------------- |
| Dashboard, desktop light    | [png](screenshots/before-dashboard-desktop-light.png)                    | [png](screenshots/after-dashboard-desktop-light.png)                   |
| Dashboard, desktop dark     | [png](screenshots/before-dashboard-desktop-dark.png)                     | [png](screenshots/after-dashboard-desktop-dark.png)                    |
| Dashboard, phone light      | [png](screenshots/before-dashboard-mobile-light.png)                     | [png](screenshots/after-dashboard-mobile-light.png)                    |
| Dashboard, phone dark       | [png](screenshots/before-dashboard-mobile-dark.png)                      | [png](screenshots/after-dashboard-mobile-dark.png)                     |
| Rail, desktop light / dark  | none (new state)                                                         | [light](screenshots/after-dashboard-rail-desktop-light.png), [dark](screenshots/after-dashboard-rail-desktop-dark.png)       |
| Hidden, desktop light / dark | none (new state)                                                        | [light](screenshots/after-dashboard-hidden-desktop-light.png), [dark](screenshots/after-dashboard-hidden-desktop-dark.png)   |
| Visitor menu, desktop light | [png](screenshots/before-visitor-desktop-light.png)                      | [png](screenshots/after-visitor-desktop-light.png)                     |
| Visitor menu, desktop dark  | [png](screenshots/before-visitor-desktop-dark.png)                       | [png](screenshots/after-visitor-desktop-dark.png)                      |
| Visitor menu, phone light   | [png](screenshots/before-visitor-mobile-light.png)                       | [png](screenshots/after-visitor-mobile-light.png)                      |
| Visitor menu, phone dark    | [png](screenshots/before-visitor-mobile-dark.png)                        | [png](screenshots/after-visitor-mobile-dark.png)                       |
| Help close, desktop light   | [png](screenshots/before-help-desktop-light.png)                         | [png](screenshots/after-help-desktop-light.png)                        |
| Help close, desktop dark    | [png](screenshots/before-help-desktop-dark.png)                          | [png](screenshots/after-help-desktop-dark.png)                         |
| Help close, phone light     | [png](screenshots/before-help-mobile-light.png)                          | [png](screenshots/after-help-mobile-light.png)                         |
| Help close, phone dark                  | [png](screenshots/before-help-mobile-dark.png)                           | [png](screenshots/after-help-mobile-dark.png)                                                                               |
| Visitor Help close, desktop light / dark | [light](screenshots/before-help-desktop-light.png), [dark](screenshots/before-help-desktop-dark.png) | [light](screenshots/after-visitor-help-desktop-light.png), [dark](screenshots/after-visitor-help-desktop-dark.png)          |
| Visitor Help close, phone light / dark  | [light](screenshots/before-help-mobile-light.png), [dark](screenshots/before-help-mobile-dark.png) | [light](screenshots/after-visitor-help-mobile-light.png), [dark](screenshots/after-visitor-help-mobile-dark.png)            |
| Rail tooltip (Snake), desktop light / dark | none (rework check)                                                   | [light](screenshots/after-dashboard-rail-tooltip-desktop-light.png), [dark](screenshots/after-dashboard-rail-tooltip-desktop-dark.png) |

### Final project check

Command: `python scripts/devops.py check` (exit 0)

```text
[... 785 lines omitted ...]
  ✓  59 [desktop-dark] › tests\e2e\screens.spec.js:282:5 › Tokens › filters by type and state in the browser (398ms)
  ✓  61 [desktop-dark] › tests\e2e\screens.spec.js:305:5 › Logs › shows the log entries newest first with severity, logger, and message (414ms)
  ✓  60 [desktop-dark] › tests\e2e\screens.spec.js:293:5 › Tokens › revokes a token in place with DELETE /api/tokens/{id} after a confirmation (491ms)
  ✓  62 [desktop-dark] › tests\e2e\screens.spec.js:319:5 › Logs › filters the whole buffer by level and by text (430ms)
  ✓  63 [desktop-dark] › tests\e2e\screens.spec.js:336:5 › Changelog › shows each release with its status, date, and entries grouped by category (427ms)
  ✓  64 [desktop-dark] › tests\e2e\screens.spec.js:352:5 › Changelog › says when the server has no CHANGELOG.md (334ms)
  64 passed (19.6s)
Command: C:\Dev-Projects\hiscores\.plan\work\T0037-add-the-todos-side-bar-three-dot-view\gradlew.bat --console=plain build
Process ID: 36252
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by net.rubygrapefruit.platform.internal.NativeLibraryLoader in an unnamed module (file:/C:/Users/giova/.gradle/wrapper/dists/gradle-9.7.0-bin/d4tj7w02tcgubx9zk9hbippn6/gradle-9.7.0/lib/native-platform-0.22-milestone-29.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled
> Task :server:compileJava UP-TO-DATE
> Task :server:processResources UP-TO-DATE
> Task :server:classes UP-TO-DATE
> Task :server:jar
> Task :server:startScripts
> Task :server:distTar
> Task :server:distZip
> Task :server:javadoc UP-TO-DATE
> Task :server:javadocJar UP-TO-DATE
> Task :server:sourcesJar UP-TO-DATE
> Task :server:assemble
> Task :server:checkstyleMain UP-TO-DATE
> Task :server:compileTestJava UP-TO-DATE
> Task :server:processTestResources NO-SOURCE
> Task :server:testClasses UP-TO-DATE
> Task :server:checkstyleTest UP-TO-DATE
> Task :server:slowTest UP-TO-DATE
> Task :server:spotlessGroovyGradle UP-TO-DATE
> Task :server:spotlessGroovyGradleCheck UP-TO-DATE
> Task :server:spotlessJava UP-TO-DATE
> Task :server:spotlessJavaCheck UP-TO-DATE
> Task :server:spotlessCheck UP-TO-DATE
> Task :server:test UP-TO-DATE
> Task :server:check UP-TO-DATE
> Task :server:build
BUILD SUCCESSFUL in 7s
18 actionable tasks: 4 executed, 14 up-to-date
```

### Merge verification

Command: `python scripts/devops.py check` (exit 0)

```text
[... 785 lines omitted ...]
  ✓  59 [desktop-dark] › tests\e2e\screens.spec.js:282:5 › Tokens › filters by type and state in the browser (359ms)
  ✓  60 [desktop-dark] › tests\e2e\screens.spec.js:293:5 › Tokens › revokes a token in place with DELETE /api/tokens/{id} after a confirmation (456ms)
  ✓  61 [desktop-dark] › tests\e2e\screens.spec.js:305:5 › Logs › shows the log entries newest first with severity, logger, and message (375ms)
  ✓  62 [desktop-dark] › tests\e2e\screens.spec.js:319:5 › Logs › filters the whole buffer by level and by text (378ms)
  ✓  63 [desktop-dark] › tests\e2e\screens.spec.js:336:5 › Changelog › shows each release with its status, date, and entries grouped by category (367ms)
  ✓  64 [desktop-dark] › tests\e2e\screens.spec.js:352:5 › Changelog › says when the server has no CHANGELOG.md (251ms)
  64 passed (18.0s)
Command: C:\Dev-Projects\hiscores\.plan\work\T0037-add-the-todos-side-bar-three-dot-view\gradlew.bat --console=plain build
Process ID: 30524
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by net.rubygrapefruit.platform.internal.NativeLibraryLoader in an unnamed module (file:/C:/Users/giova/.gradle/wrapper/dists/gradle-9.7.0-bin/d4tj7w02tcgubx9zk9hbippn6/gradle-9.7.0/lib/native-platform-0.22-milestone-29.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled
> Task :server:compileJava UP-TO-DATE
> Task :server:processResources UP-TO-DATE
> Task :server:classes UP-TO-DATE
> Task :server:jar
> Task :server:startScripts
> Task :server:distTar
> Task :server:distZip
> Task :server:javadoc UP-TO-DATE
> Task :server:javadocJar UP-TO-DATE
> Task :server:sourcesJar UP-TO-DATE
> Task :server:assemble
> Task :server:checkstyleMain UP-TO-DATE
> Task :server:compileTestJava UP-TO-DATE
> Task :server:processTestResources NO-SOURCE
> Task :server:testClasses UP-TO-DATE
> Task :server:checkstyleTest UP-TO-DATE
> Task :server:slowTest UP-TO-DATE
> Task :server:spotlessGroovyGradle UP-TO-DATE
> Task :server:spotlessGroovyGradleCheck UP-TO-DATE
> Task :server:spotlessJava UP-TO-DATE
> Task :server:spotlessJavaCheck UP-TO-DATE
> Task :server:spotlessCheck UP-TO-DATE
> Task :server:test UP-TO-DATE
> Task :server:check UP-TO-DATE
> Task :server:build
BUILD SUCCESSFUL in 6s
18 actionable tasks: 4 executed, 14 up-to-date
```
