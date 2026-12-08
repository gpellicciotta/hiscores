# T0023 validation proof

## Commands
- `./gradlew build` (compile, checkstyle, spotless, javadoc, unit tests): `BUILD SUCCESSFUL`.
- `./gradlew :server:test`: new `ChangelogParserTest` (7), `LogBufferTest` (8), and the new `ServerEndToEndTest` cases (status shape, not connected, admin session count, changelog 200 and 404, logs, secret redaction, refused shutdown, accepted shutdown with 503 while stopping) all `PASSED`; 354 `PASSED`, 0 `FAILED` across the server suite.
- `python -m pytest scripts/tests -q`: `27 passed`.
- `lint-markdown check --offline`: only `README.md:41:4: MD014 Relative link 'PLAN.md' does not resolve`, which comes from the worktree having no `PLAN.md` and predates this task.

## Not verified
- `python scripts/devops.py check` stops at the lint step on the `README.md` to `PLAN.md` link above, and `devops test` stops at `vitest` (no `node_modules` in the worktree). Neither relates to this change.
- The slow MariaDB tests were skipped (no Docker here), so the new `TokenRepositoryIntegrationTest.countActiveSessionsCountsOnlySessionsThatHaveNotExpired` and the SQL of `TokenRepository.countActiveSessions` did not run against a database. The test compiles.
- I wrote the implementation in the same pass as the tests, so I did not capture a failing-test run before implementing.

## Terminal output
```text
$ ./gradlew build --console=plain | grep -E "BUILD|FAILED"
BUILD SUCCESSFUL in 1s
$ ./gradlew :server:test --console=plain | grep -E "(ChangelogParserTest|LogBufferTest).*PASSED"
ChangelogParserTest > splitsEachBulletAtItsFirstColonAndSpaceIntoCategoryAndText() PASSED
ChangelogParserTest > ignoresTextBeforeTheFirstReleaseHeading() PASSED
ChangelogParserTest > rendersTheWireShapeWithNullDatesAndEntries() PASSED
ChangelogParserTest > joinsIndentedContinuationLinesWithASpace() PASSED
ChangelogParserTest > keepsTheReleasesInFileOrderWithoutThePrefixV() PASSED
ChangelogParserTest > readsNothingFromAMissingFile(Path) PASSED
ChangelogParserTest > derivesTheStatusAndDateFromTheHeadingTags() PASSED
LogBufferTest > numbersEntriesInArrivalOrderAndKeepsTheNumbersAfterDropping() PASSED
LogBufferTest > capturesJavaLoggingRecordsWithTheirSeverityLoggerAndFormattedMessage() PASSED
LogBufferTest > readsAPageInEitherDirectionWithBounds() PASSED
LogBufferTest > dropsTheOldestEntriesBeyondItsCapacity() PASSED
LogBufferTest > keepsEntriesAtTheLevelOrWorse() PASSED
LogBufferTest > matchesTextInTheLoggerOrTheMessageIgnoringCase() PASSED
LogBufferTest > neverStoresARegisteredSecretOrABearerToken() PASSED
LogBufferTest > parsesSeverityNamesAndRejectsOthers() PASSED
ServerEndToEndTest > neverWritesTheShutdownTokenOrASessionTokenToTheLogs() PASSED
ServerEndToEndTest > statusEndpointShowsTheSessionCountToAdminsOnly() PASSED
ServerEndToEndTest > logsEndpointListsRecentEntriesNewestFirstForAdminsOnly() PASSED
ServerEndToEndTest > shutdownIsRefusedWithoutTheAdminRoleOrTheShutdownToken() PASSED
ServerEndToEndTest > shutdownWithTheTokenStopsTheServerAfterAShortDelay() PASSED
ServerEndToEndTest > statusEndpointIsNotConnectedWhenTheDatabaseIsDown() PASSED
ServerEndToEndTest > statusEndpointReportsTheDocumentedShapeToAnonymousCallers() PASSED
ServerEndToEndTest > changelogEndpointAnswersNotFoundWithoutAChangelogFile() PASSED
ServerEndToEndTest > changelogEndpointServesTheReleasesOfTheConfiguredFile() PASSED
BUILD SUCCESSFUL in 8s
$ python -m pytest scripts/tests -q | tail -1
27 passed in 1.96s
```
