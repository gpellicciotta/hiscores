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
