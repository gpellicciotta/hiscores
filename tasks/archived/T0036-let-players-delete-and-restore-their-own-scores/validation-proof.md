## Walkthrough & Validation

### Summary
- Added `scores.deleted-by-user-id` in schema `0.2` (`setup-db.sql`, `upgrade-db.sql`, `Versions`, `SchemaManager`, `HiscoreRepository`), recording who moved a score to the recycle bin and clearing it on restore.
- Updated `ScoreRoutes` and `RecycleBinRoutes` so signed-in players can delete their own scores, view and purge/empty scores they deleted themselves, and restore only scores they deleted themselves; game owners and administrators keep their permissions.
- Added batch routes `POST /api/recycle-bin/restore`, `POST /api/recycle-bin/purge`, `POST /api/notifications/read`, and `POST /api/notifications/discard` with per-item mixed-outcome reporting.
- Updated [rest-api-spec.md](../../../../docs/specs/rest-api-spec.md), [data-model-spec.md](../../../../docs/specs/data-model-spec.md), and [CHANGELOG.md](../../../../CHANGELOG.md).
- UI screenshots: not applicable (server, schema, and specification changes only; no UI files changed).

### Red Phase (Before Implementation)
Command: `.\gradlew.bat :server:test --console=plain --tests "*ScoreRoutesTest" --tests "*RecycleBinRoutesTest" --tests "*NotificationRoutesTest" --tests "*VersionsSqlTagCoverageTest" --tests "*SchemaScriptTest"`
Exit code: `1`

```text
[... 540 lines omitted ...]
NotificationRoutesTest > batchDiscardDiscardsOwnNotificationsAndReportsUnknownOrForeign() FAILED
    org.opentest4j.AssertionFailedError at NotificationRoutesTest.java:388
NotificationRoutesTest > anAddScoreTokenIsNotARegisteredCaller() FAILED
    org.opentest4j.AssertionFailedError at NotificationRoutesTest.java:349
NotificationRoutesTest > batchRoutesValidateCredentialsAndBody() FAILED
    org.opentest4j.AssertionFailedError at NotificationRoutesTest.java:114
NotificationRoutesTest > batchMarkReadMarksOwnNotificationsAndReportsUnknownOrForeign() FAILED
    org.opentest4j.AssertionFailedError at NotificationRoutesTest.java:363
RecycleBinRoutesTest > listsAndPurgesScoresThePlayerDeletedThemselvesOnly() FAILED
    org.opentest4j.AssertionFailedError at RecycleBinRoutesTest.java:473
RecycleBinRoutesTest > batchRestoreRestoresGamesAndScoresWithMixedOutcomes() FAILED
    org.opentest4j.AssertionFailedError at RecycleBinRoutesTest.java:524
RecycleBinRoutesTest > batchRestoreAllowsPlayerSelfDeletedScoreOnlyAndValidatesBody() FAILED
    org.opentest4j.AssertionFailedError at RecycleBinRoutesTest.java:544
RecycleBinRoutesTest > emptyingTheBinPurgesOnlyTheScoresThePlayerDeletedThemselves() FAILED
    org.opentest4j.AssertionFailedError at RecycleBinRoutesTest.java:491
RecycleBinRoutesTest > batchPurgeDeletesGamesAndScoresWithMixedOutcomes() FAILED
    org.opentest4j.AssertionFailedError at RecycleBinRoutesTest.java:585
SchemaScriptTest > scoresRecordTheDeletingUserWithSetNullForeignKey() FAILED
    org.opentest4j.AssertionFailedError at SchemaScriptTest.java:104
ScoreRoutesTest > aPlayerRestoresAndReadsAScoreTheyDeletedThemselves() FAILED
    org.opentest4j.AssertionFailedError at ScoreRoutesTest.java:746
ScoreRoutesTest > theOwnerAndAdminCanRestoreAScoreDeletedByItsPlayer() FAILED
    org.opentest4j.AssertionFailedError at ScoreRoutesTest.java:775
ScoreRoutesTest > aPlayerDeletesTheirOwnScoreAndNotifiesNobody() FAILED
    org.opentest4j.AssertionFailedError at ScoreRoutesTest.java:633
VersionsSqlTagCoverageTest > codebaseVersionIsTheNewestSupportedAndTaggedVersion() FAILED
    org.opentest4j.AssertionFailedError at VersionsSqlTagCoverageTest.java:68
119 tests completed, 14 failed
> Task :server:test FAILED
BUILD FAILED in 15s
```

### Green Phase (Java Build and Tests)
Command: `.\gradlew.bat check build --console=plain`
Exit code: `0`

```text
[... 5460 lines omitted ...]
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
> Task :server:startScripts
> Task :server:distTar
> Task :server:distZip
> Task :server:assemble
> Task :server:build
BUILD SUCCESSFUL in 30s
18 actionable tasks: 9 executed, 9 up-to-date
```

Note: MariaDB `@Tag("slow")` integration tests (including the new `MysqlUpgradeIntegrationTest.upgradesAZeroOneDatabaseAndRunsDeleteRestoreAndBatchFlows`) were skipped because `HISCORES_TEST_DB_JDBC_URL` is not set and Docker is not installed in this environment.

### Full Completion Check
Command: `$env:NO_PROXY = '127.0.0.1,localhost'; $env:no_proxy = '127.0.0.1,localhost'; C:\Dev-Projects\hiscores\.venv\Scripts\python.exe scripts/devops.py check`
Exit code: `0`

```text
All 12 markdown files passed linting.
All checks passed!
10 files already formatted
[... 20 lines omitted ...]
BUILD SUCCESSFUL in 8s
[... 15 lines omitted ...]
integrity: PASS
conformance: PASS
integrity: PASS
conformance: PASS
[... 25 lines omitted ...]
 Test Files  13 passed (13)
      Tests  185 passed (185)
[... 10 lines omitted ...]
 Test Files  5 passed (5)
      Tests  38 passed (38)
[... 10 lines omitted ...]
============================= 66 passed in 1.97s ==============================
[... 560 lines omitted ...]
  548 passed (2.4m)
[... 70 lines omitted ...]
  64 passed (17.8s)
[... 30 lines omitted ...]
> Task :server:check UP-TO-DATE
> Task :server:build
BUILD SUCCESSFUL in 8s
18 actionable tasks: 2 executed, 16 up-to-date
```

