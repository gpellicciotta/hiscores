## Walkthrough & Validation

`npx vitest run tests/unit/add-bar.test.js` (in `webapp`, exit 1):

```text
 RUN  v5.1.2 C:/Dev-Projects/hiscores/.plan/work/T0038-replace-the-search-field-and-new-game-buttons/webapp

 ❯ tests/unit/add-bar.test.js (0 test)

⎯⎯⎯⎯⎯⎯ Failed Suites 1 ⎯⎯⎯⎯⎯⎯⎯⎯⎯

 FAIL  tests/unit/add-bar.test.js [ tests/unit/add-bar.test.js ]
Error: Cannot find module '../../src/js/views/add-bar.js' imported from C:/Dev-Projects/hiscores/.plan/work/T0038-replace-the-search-field-and-new-game-buttons/webapp/tests/unit/add-bar.test.js
 ❯ tests/unit/add-bar.test.js:2:1
      1| import { describe, expect, it } from 'vitest';
      2| import { addReason, keyAction, matchesGame } from '../../src/js/views/…
       | ^
      3|
      4| describe('game search and add', () => {

⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯[1/1]⎯

 Test Files  1 failed (1)
      Tests  no tests
   Start at  16:39:33
   Duration  237ms (worker 97%, environment 3%)
```

`npx playwright test tests/e2e/visual-t0038.spec.js --reporter=dot` (in `webapp`, exit 0):

```text
[WebServer] (node:32924) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
[WebServer] (Use `node --trace-warnings ...` to show where the warning was created)

Running 8 tests using 2 workers
(node:31800) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:25944) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:31800) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:25944) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··(node:36348) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:27356) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:36348) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:27356) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··(node:32532) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:32532) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:12864) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:12864) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··(node:17880) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:17880) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:31948) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:31948) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··
  8 passed (11.8s)
```

The temporary harness captured before and after images for Games, My games, and the gallery in four configurations.
It checked HTTP responses, console errors, exceptions, failed requests, horizontal overflow, and feedback-text contrast.
The baseline loaded the original views and stylesheet from Git; screenshots use sample data.

`.\gradlew.bat --console=plain :server:test --tests "*GameRoutesTest.checksNameAvailabilityIncludingDeletedGamesAndExactCase"` (exit 1):

```text
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by net.rubygrapefruit.platform.internal.NativeLibraryLoader in an unnamed module (file:/C:/Users/giova/.gradle/wrapper/dists/gradle-9.7.0-bin/d4tj7w02tcgubx9zk9hbippn6/gradle-9.7.0/lib/native-platform-0.22-milestone-29.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled

> Task :server:compileJava UP-TO-DATE
> Task :server:processResources UP-TO-DATE
> Task :server:classes UP-TO-DATE
> Task :server:compileTestJava
> Task :server:processTestResources NO-SOURCE
> Task :server:testClasses


> Task :server:test

GameRoutesTest > checksNameAvailabilityIncludingDeletedGamesAndExactCase() FAILED
    java.lang.NullPointerException at GameRoutesTest.java:215
1 test completed, 1 failed

> Task :server:test FAILED

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':server:test'.
> There were failing tests. See the report at: file:///C:/Dev-Projects/hiscores/.plan/work/T0038-replace-the-search-field-and-new-game-buttons/server/build/reports/tests/test/index.html

* Try:
> Run with --scan to get full insights from a Build Scan (powered by Develocity).

BUILD FAILED in 13s
4 actionable tasks: 2 executed, 2 up-to-date
```

The MariaDB integration test for name lookup is skipped without `HISCORES_TEST_DB_JDBC_URL`.
Docker is unavailable on this machine; the route tests use an isolated in-memory store.

`python scripts/devops.py check 2>&1 | Tee-Object -FilePath .plan-check-output-final.txt` (exit 0):

[... 5474 lines omitted ...]
```text
UserRoutesTest > getWithAMalformedIdentifierIsRejected() PASSED
UserRoutesTest > undoDeleteClearsTheMark() PASSED
UserRoutesTest > listReturnsEveryAccountByIdIncludingMarkedOnesWithTheUserAccountShape() PASSED
UserRoutesTest > unknownPageValueAndMissingOrMalformedBookmarkAreRejected() PASSED
UserRoutesTest > listNeedsASessionAndTheAdminRole() PASSED
UserRoutesTest > aRepeatedDeleteIsAConflict() PASSED
UserRoutesTest > undoDeleteOfAnUnmarkedAccountIsAConflict() PASSED
UserRoutesTest > pageSizeAboveTwoHundredOrBelowOneIsRejected() PASSED
UserRoutesTest > updateRejectsInvalidFieldsAndBodies() PASSED
UserRoutesTest > deleteMarksTheAccountAndRevokesItsOtherSessions() PASSED
UserRoutesTest > getOfAnUnknownAccountIsNotFoundForAnAdminAndForbiddenForOthers() PASSED
UserRoutesTest > nextAndPrevWalkTheListWithOpaqueBookmarks() PASSED
UserRoutesTest > updateChangesTheEmailAddress() PASSED
UserRoutesTest > updateOfAnUnknownAccountIsNotFoundForAnAdmin() PASSED
UserRoutesTest > adminUpdatesAnotherAccountButAUserCannot() PASSED
UserRoutesTest > aSingleShortPageHasNoBookmarks() PASSED
UserRoutesTest > routesAreListedWithTheirRealms() PASSED
UserRoutesTest > firstPageHasNoStartBookmarkAndAnEndBookmarkWhenMoreFollow() PASSED
UserRoutesTest > permanentDeleteWorksOnAMarkedAccount() PASSED
UserRoutesTest > anAdminCannotMarkTheirOwnAccount() PASSED
UserRoutesTest > lastPageHoldsTheFinalElementsAndNoEndBookmark() PASSED
UserRoutesTest > permanentDeleteOfAnUnknownAccountIsNotFound() PASSED
UserRoutesTest > getOfAnotherAccountNeedsTheAdminRole() PASSED
UserRoutesTest > permanentDeleteRemovesTheAccountAndAnswersAResult() PASSED
UserRoutesTest > anAdminMarksAnotherAccountAndEndsAllItsSessions() PASSED
UserRoutesTest > updateWithATakenEmailAddressIsAConflict() PASSED
VersionsSqlTagCoverageTest > everySupportedVersionHasATaggedUpgradeBlock() PASSED
VersionsSqlTagCoverageTest > codebaseVersionIsTheNewestSupportedAndTaggedVersion() PASSED
VersionsSqlTagCoverageTest > supportedVersionsAreStrictlyAscending() PASSED
VersionsSqlTagCoverageTest > everyUpgradeBlockRecordsItsVersion() PASSED
VersionsSqlTagCoverageTest > setupRecordsTheCodebaseVersionAsTheOnlyActiveVersion() PASSED
VersionsSqlTagCoverageTest > everySupportedVersionHasReleaseNotes() PASSED
VersionsSqlTagCoverageTest > dropScriptDropsEveryTableAndIsTolerantOfMissingOnes() PASSED
VersionsSqlTagCoverageTest > everyScriptParsesAndHoldsOnlyTaggedStatements() PASSED
VersionsSqlTagCoverageTest > scriptsNeverSwitchDatabase() PASSED
VersionsSqlTagCoverageTest > everyTaggedUpgradeVersionHasASupportedVersionEntry() PASSED
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 19s
18 actionable tasks: 9 executed, 9 up-to-date
```

The full output is retained in [check-output.txt](check-output.txt).
The check passed 600 web-app browser tests and 64 Admin Console browser tests.

`npx playwright test tests/e2e/views.spec.js --project=desktop-light --grep "retries a failed" --reporter=line` (in `webapp`, exit 1):

[... 20 lines omitted ...]
```text
  1) [desktop-light] › tests\e2e\views.spec.js:117:5 › dashboard › retries a failed availability check with the visible control 

    TimeoutError: locator.click: Timeout 3000ms exceeded.
    Call log:
      - waiting for getByRole('button', { name: 'Retry', exact: true })


      130 |         await expect(page.getByText('Could not check the game name. Try again.')).toBeVisible();
      131 |         await expect(search).toHaveValue('Pong');
    > 132 |         await page.getByRole('button', { name: 'Retry', exact: true }).click({ timeout: 3000 });
          |                                                                        ^
      133 |         await expect(page.getByRole('button', { name: 'Add', exact: true })).toBeEnabled();
      134 |         await page.getByRole('button', { name: 'Add', exact: true }).click();
      135 |         await expect(page).toHaveURL(/#\/games\/5\/edit$/u);
        at C:\Dev-Projects\hiscores\.plan\work\T0038-replace-the-search-field-and-new-game-buttons\webapp\tests\e2e\views.spec.js:132:72

    Error Context: test-results\views-dashboard-retries-a--c3865-ck-with-the-visible-control-desktop-light\error-context.md

```

```text
  2) [desktop-light] › tests\e2e\views.spec.js:139:5 › dashboard › retries a failed creation with the visible control 

    TimeoutError: locator.click: Timeout 3000ms exceeded.
    Call log:
      - waiting for getByRole('button', { name: 'Retry', exact: true })


      154 |         await expect(page.getByText('The game could not be created. Try again.')).toBeVisible();
      155 |         await expect(search).toHaveValue('Pong');
    > 156 |         await page.getByRole('button', { name: 'Retry', exact: true }).click({ timeout: 3000 });
          |                                                                        ^
      157 |         await expect(page).toHaveURL(/#\/games\/5\/edit$/u);
      158 |         expect(writes).toBe(2);
      159 |     });
        at C:\Dev-Projects\hiscores\.plan\work\T0038-replace-the-search-field-and-new-game-buttons\webapp\tests\e2e\views.spec.js:156:72

    Error Context: test-results\views-dashboard-retries-a--23da2-on-with-the-visible-control-desktop-light\error-context.md


  2 failed
    [desktop-light] › tests\e2e\views.spec.js:117:5 › dashboard › retries a failed availability check with the visible control 
    [desktop-light] › tests\e2e\views.spec.js:139:5 › dashboard › retries a failed creation with the visible control 
```

`npx playwright test tests/e2e/visual-retry-t0038.spec.js --reporter=dot` (in `webapp`, exit 0):

```text
[WebServer] (node:34072) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
[WebServer] (Use `node --trace-warnings ...` to show where the warning was created)

Running 8 tests using 2 workers
(node:25804) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:35412) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:35412) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:25804) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··(node:23032) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:31488) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:23032) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:31488) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··(node:11384) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:37484) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:11384) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:37484) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··(node:5044) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:5044) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:35640) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
(node:35640) Warning: The 'NO_COLOR' env is ignored due to the 'FORCE_COLOR' env being set.
(Use `node --trace-warnings ...` to show where the warning was created)
··
  8 passed (10.6s)
```

The visual harness exempted the deliberately mocked `503` and its browser error, and checked other errors and overflow.

`python scripts/devops.py check 2>&1 | Tee-Object -FilePath .plan-retry-check.txt` (exit 0):

[... 815 lines omitted ...]
```text
  ✓  59 [desktop-dark] › tests\e2e\screens.spec.js:282:5 › Tokens › filters by type and state in the browser (371ms)
  ✓  60 [desktop-dark] › tests\e2e\screens.spec.js:293:5 › Tokens › revokes a token in place with DELETE /api/tokens/{id} after a confirmation (460ms)
  ✓  61 [desktop-dark] › tests\e2e\screens.spec.js:305:5 › Logs › shows the log entries newest first with severity, logger, and message (365ms)
  ✓  62 [desktop-dark] › tests\e2e\screens.spec.js:319:5 › Logs › filters the whole buffer by level and by text (383ms)
  ✓  63 [desktop-dark] › tests\e2e\screens.spec.js:336:5 › Changelog › shows each release with its status, date, and entries grouped by category (376ms)
  ✓  64 [desktop-dark] › tests\e2e\screens.spec.js:352:5 › Changelog › says when the server has no CHANGELOG.md (250ms)
  64 passed (17.7s)
Command: C:\Dev-Projects\hiscores\.plan\work\T0038-replace-the-search-field-and-new-game-buttons\gradlew.bat --console=plain build
Process ID: 24564
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by net.rubygrapefruit.platform.internal.NativeLibraryLoader in an unnamed module (file:/C:/Users/giova/.gradle/wrapper/dists/gradle-9.7.0-bin/d4tj7w02tcgubx9zk9hbippn6/gradle-9.7.0/lib/native-platform-0.22-milestone-29.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled
> Task :server:compileJava UP-TO-DATE
> Task :server:processResources UP-TO-DATE
> Task :server:classes UP-TO-DATE
> Task :server:jar UP-TO-DATE
> Task :server:startScripts UP-TO-DATE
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
BUILD SUCCESSFUL in 5s
18 actionable tasks: 2 executed, 16 up-to-date
```

The full output is retained in [retry-check-output.txt](retry-check-output.txt); 608 web-app browser tests passed.
MariaDB integration remains skipped without a configured test database, as recorded above.
