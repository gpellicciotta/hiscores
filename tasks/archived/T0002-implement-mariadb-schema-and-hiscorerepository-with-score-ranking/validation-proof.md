## Walkthrough & Validation

Verified against a throwaway MariaDB 13.0.2 (local install, port 3399, bound to 127.0.0.1, removed afterward). The project targets MariaDB 11; Docker is unavailable here, so the 11 image was not exercised.

### Command
```bash
HISCORES_TEST_DB_JDBC_URL=jdbc:mariadb://127.0.0.1:3399/hiscores HISCORES_TEST_DB_USER=root ./gradlew :server:check --console=plain --rerun-tasks
```
Exit code: 0

```text
> Task :server:slowTest
HiscoreRepositoryIntegrationTest > softDeletedScoresDoNotCountAgainstTheCutoff() PASSED
HiscoreRepositoryIntegrationTest > ranksByScoreDescendingThenOldestAchievement() PASSED
HiscoreRepositoryIntegrationTest > identicalScoreAndAchievementRanksAfterTheOlderRecord() PASSED
HiscoreRepositoryIntegrationTest > loweringTheCutoffPrunesExcessScores() PASSED
HiscoreRepositoryIntegrationTest > schemaInstallIsIdempotentAndRecordsTheVersion() PASSED
HiscoreRepositoryIntegrationTest > invalidCutoffAndUnknownGameAreRejected() PASSED
HiscoreRepositoryIntegrationTest > tieWithTheLastScoreAtAnEarlierTimeDisplacesIt() PASSED
HiscoreRepositoryIntegrationTest > scoreBeyondTheCutoffIsNotStored() PASSED
HiscoreRepositoryIntegrationTest > anonymousScoreHasNoPlayerId() PASSED
HiscoreRepositoryIntegrationTest > concurrentSubmissionsNeverExceedTheCutoff() PASSED
HiscoreRepositoryIntegrationTest > betterScoreStoresAndPrunesTheLowestBeyondTheCutoff() PASSED
HiscoreRepositoryIntegrationTest > firstScoreRanksFirstAndIsStored() PASSED
HiscoreRepositoryIntegrationTest > scoresOfOtherGamesAreUntouched() PASSED
HiscoreRepositoryIntegrationTest > tieWithTheLastScoreAtALaterTimeIsNotStored() PASSED
HiscoreRepositoryIntegrationTest > raisingTheCutoffKeepsAllScoresAndAdmitsMore() PASSED
MariaDbIntegrationTest > probeReportsUpAgainstTheLocalContainer() PASSED
> Task :server:spotlessCheck
> Task :server:checkstyleMain
> Task :server:checkstyleTest
> Task :server:test
SchemaScriptTest > everyIdentifierIsLowercaseKebabCase() PASSED
SchemaScriptTest > gamesCutoffIsConstrainedAndScoresHaveARankingIndex() PASSED
SchemaScriptTest > scriptHasStatementsAndNoLeftoverComments() PASSED
SchemaScriptTest > createsEveryTableOfTheDataModel() PASSED
SchemaScriptTest > everyTableUsesUtf8mb4Bin() PASSED
SchemaScriptTest > statementsSplitOnSemicolonsAndIgnoreComments() PASSED
ScoreRankingTest > (12 tests) PASSED
[... CliTest, ServerConfigTest, ServerEndToEndTest: 19 tests PASSED ...]
BUILD SUCCESSFUL in 15s
```

### Markdown lint
Command: `python scripts/devops.py lint` — exit code 1. The only finding predates this task: `README.md:41:4: MD014 Relative link 'PLAN.md' does not resolve` (PLAN.md is an untracked link absent from the worktree). No finding concerns the edited docs.
